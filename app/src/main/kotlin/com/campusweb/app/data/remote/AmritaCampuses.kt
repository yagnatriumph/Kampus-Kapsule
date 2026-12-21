package com.campusweb.app.data.remote

data class AmritaCampus(
    val name: String,
    val loginUrl: String,
    val hostLabel: String,
    val latitude: Double,
    val longitude: Double,
    val zoom: Int = 16,
    val locationLabel: String
)

object AmritaCampuses {
    private const val AMRITAPURI_URL =
        "https://aumsam.amrita.edu/cas/login?service=https%3A%2F%2Faumsam.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"
    private const val BENGALURU_URL =
        "https://aumsblr.amrita.edu/cas/login?service=https%3A%2F%2Faumsblr.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"
    private const val COIMBATORE_URL =
        "https://aumscb.amrita.edu/cas/login?service=https%3A%2F%2Faumscb.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"
    private const val KOCHI_URL =
        "https://aumsaims.amrita.edu/cas/login?service=https%3A%2F%2Faumsaims.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"
    private const val DEFAULT_CAMPUS_URL =
        "https://aumscn.amrita.edu/cas/login?service=https%3A%2F%2Faumscn.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"

    val all: List<AmritaCampus> = listOf(
        AmritaCampus("Amritapuri", AMRITAPURI_URL, "aumsam.amrita.edu", 9.0938, 76.4919, 16, "Clappana, Kollam, Kerala"),
        AmritaCampus("Bengaluru", BENGALURU_URL, "aumsblr.amrita.edu", 12.8942, 77.6754, 16, "Kasavanahalli, Bengaluru, Karnataka"),
        AmritaCampus("Coimbatore", COIMBATORE_URL, "aumscb.amrita.edu", 10.9027, 76.9006, 16, "Ettimadai, Coimbatore, Tamil Nadu"),
        AmritaCampus("Kochi", KOCHI_URL, "aumsaims.amrita.edu", 10.0329, 76.2923, 16, "Ponekkara, Edappally, Kochi, Kerala"),
        AmritaCampus("Chennai", DEFAULT_CAMPUS_URL, "aumscn.amrita.edu", 13.2623, 80.0268, 16, "Vengal, Tiruvallur, Chennai, Tamil Nadu"),
        AmritaCampus("ASAS Kochi", DEFAULT_CAMPUS_URL, "aumscn.amrita.edu", 9.9690, 76.2974, 16, "Brahmasthanam, Edappally, Kochi, Kerala"),
        AmritaCampus("B Schools", DEFAULT_CAMPUS_URL, "aumscn.amrita.edu", 10.9027, 76.9006, 16, "Ettimadai, Coimbatore, Tamil Nadu"),
        AmritaCampus("Mysuru", DEFAULT_CAMPUS_URL, "aumscn.amrita.edu", 12.3372, 76.6203, 16, "Bogadi 2nd Stage, Mysuru, Karnataka"),
        AmritaCampus("Amaravati", DEFAULT_CAMPUS_URL, "aumscn.amrita.edu", 16.5162, 80.5112, 16, "Kuragallu, Mangalagiri, Amaravati, AP")
    )

    fun findByName(name: String): AmritaCampus? =
        all.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
}
