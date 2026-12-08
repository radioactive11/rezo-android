package com.radioactive11.rezo

// App-wide settings, the same as the iPhone app's AppConfig.swift.
object AppConfig {
    // Clerk's publishable key for the live instance (clerk.rezonance.in), the one live rezonance.in
    // uses. Publishable keys are public (the website sends its key to every browser), so it's safe
    // to ship in the app.
    //
    // After Google or Discord, sign-in comes back to Clerk's default clerk://com.radioactive11.rezo.callback
    // (see data/auth/Auth.kt), which has to be on the Clerk instance's allowlist, like the iPhone
    // app's rezo://callback.
    const val CLERK_PUBLISHABLE_KEY = "pk_live_Y2xlcmsucmV6b25hbmNlLmluJA"

    // The live rezo-srv, which accepts sign-ins from that Clerk instance.
    const val API_BASE_URL = "https://api.rezonance.in"

    // The website, for links people share (rezonance.in/track/…).
    const val SITE_URL = "https://rezonance.in"

    // The legal pages don't exist yet (rezo-web's landing links hide them too). Set these and the
    // login screen's "Terms" and "Privacy Policy" turn into links.
    val TERMS_URL: String? = null
    val PRIVACY_URL: String? = null
}
