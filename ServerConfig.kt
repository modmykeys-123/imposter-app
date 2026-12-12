package com.example.config

/**
 * Single configuration point for the IMPOSTER backend server URL and ICE (STUN/TURN) servers.
 *
 * Change [DEFAULT_SERVER_URL] to your deployed Render / Railway / Fly.io HTTPS URL before building
 * a release APK, or edit it at runtime in the app's Settings screen.
 *
 * Local testing hints:
 * - Android Emulator reaching host machine: "https://imposter-server-7j69.onrender.com"
 * - Physical phone on same Wi-Fi: "http://<YOUR_PC_LAN_IP>:3000"
 * - Production cloud server: "https://your-imposter-server.onrender.com"
 */
object ServerConfig {
    const val DEFAULT_SERVER_URL = "https://imposter-server-7j69.onrender.com"

    val STUN_SERVERS = listOf(
        "stun:stun.l.google.com:19302",
        "stun:stun1.l.google.com:19302",
        "stun:stun2.l.google.com:19302"
    )

    // Optional TURN server for strict symmetric NAT / cellular carrier networks.
    // Replace with your metered.ca / coturn credentials when deploying for production.
    const val TURN_URL: String = ""
    const val TURN_USERNAME: String = ""
    const val TURN_CREDENTIAL: String = ""

    val CATEGORIES = listOf(
        "Random",
        "Food",
        "Animals",
        "Places",
        "Movies",
        "Sports",
        "Jobs",
        "Countries",
        "Objects"
    )
}
