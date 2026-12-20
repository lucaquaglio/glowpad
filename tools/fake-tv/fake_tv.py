#!/usr/bin/env python3
"""A fake Philips Android TV (JointSPACE API v6) for testing the app on an emulator.

It serves HTTPS on 1926 with a self-signed certificate and plain HTTP on 1925, implements PIN pairing with
HTTP digest auth, and keeps state for power, volume, Ambilight and the current activity, so every screen of the
app can be exercised without the real TV.

    python3 tools/fake-tv/fake_tv.py            # PIN is printed on start
    # In the emulator, the host machine is 10.0.2.2: enter that as the TV's IP address.

Only the Python standard library and the `openssl` command are needed.
"""
import argparse
import base64
import hashlib
import hmac
import json
import os
import random
import secrets
import ssl
import subprocess
import sys
import tempfile
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

SECRET = base64.b64decode(
    "JCqdN5AcnAHgJYseUn7ER5k3qgtemfUvMRghQpTfTZq7Cvv8EPQPqfz6dDxPQPSu4gKFPWkJGw32zyASgJkHwCjU"
)
REALM = "XTV"

APPS = [
    ("Netflix", "com.netflix.ninja", "com.netflix.ninja.MainActivity"),
    ("YouTube", "com.google.android.youtube.tv", "com.google.android.apps.youtube.tv.activity.ShellActivity"),
    ("Prime Video", "com.amazon.amazonvideo.livingroom", "com.amazon.ignition.IgnitionActivity"),
    ("RaiPlay", "it.rainet.androidtv", "it.rainet.androidtv.ui.splash.SplashActivity"),
    ("Spotify", "com.spotify.tv.android", "com.spotify.tv.android.SpotifyTVActivity"),
    ("Google Play Store", "com.android.vending", "com.google.android.finsky.tvmainactivity.TvMainActivity"),
]


class Tv:
    def __init__(self, pin=None, name="65OLED803/12"):
        self.lock = threading.Lock()
        self.name = name
        self.fixed_pin = pin
        self.pending = {}  # device id -> (auth_key, timestamp, pin)
        self.users = {}  # device id -> auth_key
        self.users_file = None
        self.nonce = secrets.token_hex(16)
        self.power = "On"
        self.volume = {"muted": False, "current": 18, "min": 0, "max": 60}
        self.ambilight_power = "On"
        self.ambilight_config = {"styleName": "FOLLOW_VIDEO", "isExpert": False, "menuSetting": "NATURAL"}
        self.brightness = 7
        self.activity = {"component": {"packageName": "org.droidtv.playtv", "className": "org.droidtv.playtv.PlayTvActivity"}}
        self.channel = {"ccid": 1, "preset": "1", "name": "Rai 1"}
        self.log = []

    def event(self, text):
        line = time.strftime("%H:%M:%S ") + text
        self.log.append(line)
        print(line, flush=True)


TV = Tv()


def digest_ok(header, method, path):
    if not header or not header.startswith("Digest "):
        return None
    params = {}
    for part in header[7:].split(","):
        if "=" in part:
            k, v = part.strip().split("=", 1)
            params[k] = v.strip('"')
    user = params.get("username")
    # A phone pairing again (e.g. after a certificate change) signs the grant with its new pending key, while
    # normal commands use the key it was granted.
    if path.endswith("/pair/grant") and user in TV.pending:
        password = TV.pending[user][0]
    else:
        password = TV.users.get(user)
    if password is None:
        return None
    ha1 = hashlib.md5(f"{user}:{REALM}:{password}".encode()).hexdigest()
    if params.get("uri") != path:
        return None
    ha2 = hashlib.md5(f"{method}:{path}".encode()).hexdigest()
    if params.get("qop"):
        expected = hashlib.md5(
            f"{ha1}:{params['nonce']}:{params['nc']}:{params['cnonce']}:{params['qop']}:{ha2}".encode()
        ).hexdigest()
    else:
        expected = hashlib.md5(f"{ha1}:{params['nonce']}:{ha2}".encode()).hexdigest()
    return user if expected == params.get("response") and params.get("nonce") == TV.nonce else None


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        pass

    def send_json(self, code, body=None):
        data = b"" if body is None else json.dumps(body).encode()
        self.send_response(code)
        if body is not None:
            self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def challenge(self):
        self.send_response(401)
        self.send_header("WWW-Authenticate", f'Digest realm="{REALM}", qop="auth,auth-int", nonce="{TV.nonce}", opaque="{secrets.token_hex(8)}"')
        self.send_header("Content-Length", "0")
        self.end_headers()

    def body(self):
        length = int(self.headers.get("Content-Length") or 0)
        raw = self.rfile.read(length) if length else b""
        try:
            return json.loads(raw or b"{}")
        except json.JSONDecodeError:
            return None

    def route(self, method):
        path = self.path.split("?")[0]
        TV.event(f"{method} {path}")
        if path == "/fake/power" and method == "POST":
            # Test hook, like pressing the TV's own power button: curl -X POST localhost:1925/fake/power -d Standby
            TV.power = self.rfile.read(int(self.headers.get("Content-Length", 0))).decode().strip() or "On"
            TV.event(f"POWER {TV.power} (fake hook)")
            return self.send_json(200)
        if not path.startswith("/6/"):
            return self.send_json(404, {"error": "not found"})
        endpoint = path[3:]
        body = self.body() if method == "POST" else None
        secure = isinstance(self.connection, ssl.SSLSocket)

        if TV.power == "Standby" and endpoint not in ("system", "powerstate"):
            # In standby the TV keeps answering a few calls; real deep standby drops off the network entirely.
            pass

        public = {"system", "pair/request"}
        if endpoint not in public:
            if not secure:
                return self.send_json(403, {"error": "use https"})
            user = digest_ok(self.headers.get("Authorization"), method, self.path)
            if endpoint == "pair/grant":
                if user is None or user not in TV.pending:
                    return self.challenge()
            elif user is None or user not in TV.users:
                return self.challenge()
        handler = getattr(self, f"{method.lower()}_" + endpoint.replace("/", "_"), None)
        if handler is None:
            return self.send_json(404, {"error": f"unknown endpoint {endpoint}"})
        with TV.lock:
            return handler(body) if method == "POST" else handler()

    def do_GET(self):
        self.route("GET")

    def do_POST(self):
        self.route("POST")

    # --- system and pairing ---
    def get_system(self):
        self.send_json(200, {
            "menulanguage": "Italian", "name": TV.name, "country": "Italy",
            "serialnumber_encrypted": "fake", "softwareversion_encrypted": "fake", "model_encrypted": "fake",
            "deviceid_encrypted": "fake", "nettvversion": "6.0.2", "epgsource": "one",
            "api_version": {"Major": 6, "Minor": 2, "Patch": 0},
            "featuring": {"jsonfeatures": {}, "systemfeatures": {
                "tvtype": "consumer", "content": ["dmr", "dms_tad"], "tvsearch": "intent",
                "pairing_type": "digest_auth_pairing", "secured_transport": "true", "companion_screen": "true"}},
            "os_type": "MSAF_2019_P",
        })

    def post_pair_request(self, body):
        device = (body or {}).get("device", {})
        device_id = device.get("id")
        if not device_id:
            return self.send_json(200, {"error_id": "INVALID_PARAMETER", "error_text": "missing device id"})
        auth_key = secrets.token_hex(32)
        timestamp = int(time.time())
        pin = TV.fixed_pin or f"{random.randint(0, 9999):04d}"
        TV.pending[device_id] = (auth_key, timestamp, pin)
        TV.event(f"PAIRING: PIN shown on the TV is {pin} (device {device.get('app_name')})")
        self.send_json(200, {"error_id": "SUCCESS", "error_text": "Authorization required", "auth_key": auth_key, "timestamp": timestamp, "timeout": 60})

    def post_pair_grant(self, body):
        auth = (body or {}).get("auth", {})
        device_id = (body or {}).get("device", {}).get("id")
        pending = TV.pending.get(device_id)
        if not pending:
            return self.send_json(200, {"error_id": "INVALID_PARAMETER"})
        auth_key, timestamp, pin = pending
        expected = base64.b64encode(hmac.new(SECRET, f"{timestamp}{pin}".encode(), hashlib.sha1).hexdigest().encode()).decode()
        if auth.get("pin") != pin or auth.get("auth_signature") != expected:
            TV.event("PAIRING: wrong PIN")
            return self.send_json(200, {"error_id": "INVALID_PIN", "error_text": "Pairing failed"})
        # Like the 65OLED803 seems to do: a phone id that is already paired keeps its first key.
        TV.users.setdefault(device_id, auth_key)
        del TV.pending[device_id]
        # Write a sibling file and swap it in, so a kill mid-write can't leave a truncated users.json.
        temporary = TV.users_file + ".tmp"
        with open(temporary, "w") as f:
            json.dump(TV.users, f)
        os.replace(temporary, TV.users_file)
        TV.event("PAIRING: success")
        self.send_json(200, {"error_id": "SUCCESS", "error_text": "Pairing completed"})

    # --- remote ---
    def post_input_key(self, body):
        key = (body or {}).get("key")
        if not key:
            return self.send_json(400)
        TV.event(f"KEY {key}")
        if key == "Standby":
            TV.power = "Standby" if TV.power == "On" else "On"
        elif key == "VolumeUp":
            TV.volume["current"] = min(TV.volume["max"], TV.volume["current"] + 1); TV.volume["muted"] = False
        elif key == "VolumeDown":
            TV.volume["current"] = max(0, TV.volume["current"] - 1)
        elif key == "Mute":
            TV.volume["muted"] = not TV.volume["muted"]
        elif key in ("ChannelStepUp", "ChannelStepDown"):
            step = 1 if key == "ChannelStepUp" else -1
            TV.channel["preset"] = str(max(1, int(TV.channel["preset"]) + step))
            TV.channel["name"] = f"Channel {TV.channel['preset']}"
            TV.activity = {"component": {"packageName": "org.droidtv.playtv", "className": "org.droidtv.playtv.PlayTvActivity"}}
        elif key == "Home":
            TV.activity = {"component": {"packageName": "com.google.android.tvlauncher", "className": "com.google.android.tvlauncher.MainActivity"}}
        self.send_json(200)

    def get_powerstate(self):
        self.send_json(200, {"powerstate": TV.power})

    def post_powerstate(self, body):
        TV.power = (body or {}).get("powerstate", TV.power)
        TV.event(f"POWER {TV.power}")
        self.send_json(200)

    def get_audio_volume(self):
        self.send_json(200, TV.volume)

    def post_audio_volume(self, body):
        TV.volume.update({k: v for k, v in (body or {}).items() if k in ("muted", "current")})
        TV.event(f"VOLUME {TV.volume}")
        self.send_json(200)

    # --- ambilight ---
    def get_ambilight_power(self):
        self.send_json(200, {"power": TV.ambilight_power})

    def post_ambilight_power(self, body):
        TV.ambilight_power = (body or {}).get("power", "On")
        TV.event(f"AMBILIGHT power {TV.ambilight_power}")
        self.send_json(200)

    def get_ambilight_currentconfiguration(self):
        off = {"styleName": "OFF", "isExpert": False}
        self.send_json(200, TV.ambilight_config if TV.ambilight_power == "On" else off)

    def post_ambilight_currentconfiguration(self, body):
        TV.ambilight_config = body or {}
        if "algorithm" in TV.ambilight_config:
            # The real TV answers with the algorithm inside the color settings.
            TV.ambilight_config.setdefault("colorSettings", {})["algorithm"] = TV.ambilight_config.pop("algorithm")
        TV.ambilight_power = "On"
        TV.event(f"AMBILIGHT config {json.dumps(TV.ambilight_config)}")
        self.send_json(200)

    def get_ambilight_mode(self):
        self.send_json(200, {"current": "internal"})

    def post_ambilight_mode(self, body):
        self.send_json(200)

    def get_ambilight_lounge(self):
        self.send_json(200, {"color": {"hue": 25, "saturation": 180, "brightness": 255}, "colordelta": {"hue": 0, "saturation": 0, "brightness": 0}, "speed": 0, "mode": "Default"})

    def post_ambilight_lounge(self, body):
        TV.ambilight_config = {"styleName": "Lounge light", "isExpert": False}
        TV.event("AMBILIGHT lounge")
        self.send_json(200)

    def get_ambilight_supportedstyles(self):
        self.send_json(200, {"supportedStyles": [
            {"styleName": "FOLLOW_VIDEO", "algorithms": ["STANDARD", "NATURAL", "IMMERSIVE", "VIVID", "GAME", "COMFORT", "RELAX"]},
            {"styleName": "FOLLOW_AUDIO", "algorithms": ["ENERGY_ADAPTIVE_BRIGHTNESS", "ENERGY_ADAPTIVE_COLORS", "VU_METER", "SPECTRUM_ANALYZER"]},
            {"styleName": "FOLLOW_COLOR", "algorithms": ["MANUAL_HUE", "HOT_LAVA", "DEEP_WATER", "FRESH_NATURE"], "maxTuning": 255, "maxSpeed": 255},
            {"styleName": "Lounge light"}]})

    def get_ambilight_topology(self):
        self.send_json(200, {"layers": 1, "left": 4, "top": 9, "right": 4, "bottom": 0})

    def get_menuitems_settings_structure(self):
        self.send_json(200, {"node": {"node_id": 2131230761, "type": "PARENT_NODE", "context": "ambilight", "data": {"nodes": [
            {"node_id": 2131230769, "type": "SLIDER_NODE", "context": "ambilight_brightness",
             "data": {"slider_data": {"min": 0, "max": 10, "step_size": 1}}}]}}})

    def post_menuitems_settings_update(self, body):
        try:
            TV.brightness = int(body["values"][0]["value"]["data"]["value"])
        except (KeyError, IndexError, TypeError, ValueError):
            pass
        TV.event(f"SETTINGS {json.dumps(body)}")
        self.send_json(200)

    def post_menuitems_settings_current(self, body):
        nodes = [n.get("nodeid") for n in (body or {}).get("nodes", [])]
        self.send_json(200, {"values": [{"value": {"Nodeid": n, "Controllable": True, "Available": True,
                                                    "data": {"value": TV.brightness}}} for n in nodes]})

    # --- activities ---
    def get_activities_current(self):
        self.send_json(200, TV.activity)

    def get_activities_tv(self):
        self.send_json(200, {"channel": TV.channel, "channelList": {"id": "allter", "version": "1"}})

    def post_activities_launch(self, body):
        component = ((body or {}).get("intent") or {}).get("component") or {}
        TV.activity = {"component": component}
        TV.event(f"LAUNCH {component.get('packageName')}")
        query = (body["intent"].get("extras") or {}).get("query", "") if component else ""
        if component.get("packageName") == "com.google.android.katniss" and query.startswith("HDMI"):
            # Like the real TV: the Assistant is in front for about two seconds, then the TV app shows the input.
            assistant = TV.activity

            def switch():
                with TV.lock:
                    if TV.activity is not assistant:
                        return  # Something else was opened in the meantime.
                    TV.activity = {"component": {"packageName": "org.droidtv.playtv", "className": "org.droidtv.playtv.PlayTvActivity"}}
                    TV.event(f"INPUT {query}")
            threading.Timer(2, switch).start()
        self.send_json(200)

    def get_applications(self):
        self.send_json(200, {"version": 1, "applications": [
            {"intent": {"component": {"packageName": p, "className": c}, "action": "empty"},
             "label": label, "order": i, "id": f"{c}-{p}", "type": "app"}
            for i, (label, p, c) in enumerate(APPS)]})

    def get_network_devices(self):
        self.send_json(200, [{"type": "Wifi", "mac": "aa:bb:cc:dd:ee:ff", "ip": "10.0.2.2", "wake-on-lan": "Enabled"}])


def make_certificate(directory):
    cert, key = os.path.join(directory, "cert.pem"), os.path.join(directory, "key.pem")
    if os.path.exists(cert) and os.path.exists(key):
        return cert, key
    subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "3650", "-subj", "/CN=Fake Philips TV",
                    "-keyout", key, "-out", cert], check=True, capture_output=True)
    return cert, key


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--pin", help="fixed 4-digit PIN instead of a random one")
    parser.add_argument("--bind", default="0.0.0.0", help="address to listen on; two fake TVs need one each")
    parser.add_argument("--name", help="model the TV reports, e.g. 43PUS6503/12")
    parser.add_argument("--state", help="directory that keeps the certificate and paired phones across restarts, "
                                        "like a real TV; without it every start is a factory-fresh TV")
    args = parser.parse_args()
    TV.fixed_pin = args.pin
    TV.name = args.name or TV.name
    state_dir = args.state or tempfile.mkdtemp()
    os.makedirs(state_dir, exist_ok=True)
    TV.users_file = os.path.join(state_dir, "users.json")
    if os.path.exists(TV.users_file):
        with open(TV.users_file) as f:
            TV.users = json.load(f)

    https = ThreadingHTTPServer((args.bind, 1926), Handler)
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    context.load_cert_chain(*make_certificate(state_dir))
    https.socket = context.wrap_socket(https.socket, server_side=True)
    http = ThreadingHTTPServer((args.bind, 1925), Handler)
    threading.Thread(target=http.serve_forever, daemon=True).start()
    print("Fake Philips TV on https://0.0.0.0:1926/6/ and http://0.0.0.0:1925/6/", flush=True)
    try:
        https.serve_forever()
    except KeyboardInterrupt:
        sys.exit(0)


if __name__ == "__main__":
    main()
