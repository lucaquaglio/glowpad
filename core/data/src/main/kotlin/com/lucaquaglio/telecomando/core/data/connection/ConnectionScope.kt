package com.lucaquaglio.telecomando.core.data.connection

import javax.inject.Qualifier

/** The application-wide scope that keeps the connection while the app is on screen. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ConnectionScope
