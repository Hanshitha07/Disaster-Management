package com.example.core.location

import com.example.data.model.SafeShelter
import java.util.Locale

enum class OfflinePlaceType {
    CITY,
    TOWN,
    VILLAGE,
    HOSPITAL,
    SHELTER,
    RESCUE_HUB,
    LANDMARK
}

data class OfflinePlace(
    val id: String,
    val name: String,
    val lat: Double,
    val lng: Double,
    val type: OfflinePlaceType,
    val mandalOrDistrict: String,
    val details: String = "",
    val minZoom: Int = 10
)

enum class OfflineVectorLineType {
    RIVER_KRISHNA,
    CANAL,
    NATIONAL_HIGHWAY,
    STATE_HIGHWAY,
    ARTERIAL_ROAD,
    RAILWAY
}

data class OfflineVectorLine(
    val id: String,
    val label: String,
    val type: OfflineVectorLineType,
    val points: List<Pair<Double, Double>>,
    val minZoom: Int = 8
)

data class OfflineWaterPolygon(
    val id: String,
    val label: String,
    val points: List<Pair<Double, Double>>
)

data class RegionalJumpPreset(
    val id: String,
    val label: String,
    val centerLat: Double,
    val centerLng: Double,
    val zoom: Int,
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double
)

object OfflineMapData {

    val jumpPresets: List<RegionalJumpPreset> = listOf(
        RegionalJumpPreset(
            id = "guindy_chennai",
            label = "Guindy / Anna Univ (20km)",
            centerLat = 13.0109,
            centerLng = 80.2354,
            zoom = 12,
            minLat = 12.88,
            maxLat = 13.14,
            minLng = 80.10,
            maxLng = 80.32
        ),
        RegionalJumpPreset(
            id = "chennai_south",
            label = "Velachery / OMR / Tambaram",
            centerLat = 12.9560,
            centerLng = 80.2050,
            zoom = 12,
            minLat = 12.88,
            maxLat = 13.03,
            minLng = 80.10,
            maxLng = 80.28
        ),
        RegionalJumpPreset(
            id = "chennai_central",
            label = "T. Nagar / Central / Adyar",
            centerLat = 13.0450,
            centerLng = 80.2450,
            zoom = 12,
            minLat = 12.99,
            maxLat = 13.11,
            minLng = 80.17,
            maxLng = 80.30
        ),
        RegionalJumpPreset(
            id = "corridor",
            label = "All Guntur-VJA-Amaravati",
            centerLat = 16.4350,
            centerLng = 80.5550,
            zoom = 11,
            minLat = 16.25,
            maxLat = 16.62,
            minLng = 80.35,
            maxLng = 80.78
        ),
        RegionalJumpPreset(
            id = "guntur",
            label = "Guntur",
            centerLat = 16.3067,
            centerLng = 80.4365,
            zoom = 13,
            minLat = 16.24,
            maxLat = 16.38,
            minLng = 80.36,
            maxLng = 80.52
        ),
        RegionalJumpPreset(
            id = "vijayawada",
            label = "Vijayawada",
            centerLat = 16.5062,
            centerLng = 80.6480,
            zoom = 13,
            minLat = 16.45,
            maxLat = 16.58,
            minLng = 80.56,
            maxLng = 80.74
        ),
        RegionalJumpPreset(
            id = "amaravati",
            label = "Amaravati",
            centerLat = 16.5167,
            centerLng = 80.5167,
            zoom = 13,
            minLat = 16.46,
            maxLat = 16.59,
            minLng = 80.42,
            maxLng = 80.60
        ),
        RegionalJumpPreset(
            id = "mangalagiri",
            label = "Mangalagiri",
            centerLat = 16.4307,
            centerLng = 80.5680,
            zoom = 13,
            minLat = 16.38,
            maxLat = 16.49,
            minLng = 80.51,
            maxLng = 80.63
        ),
        RegionalJumpPreset(
            id = "tenali",
            label = "Tenali",
            centerLat = 16.2428,
            centerLng = 80.6400,
            zoom = 13,
            minLat = 16.19,
            maxLat = 16.30,
            minLng = 80.58,
            maxLng = 80.71
        )
    )

    val waterPolygons: List<OfflineWaterPolygon> = listOf(
        OfflineWaterPolygon(
            id = "adyar_estuary_floodplain",
            label = "Adyar River Basin",
            points = listOf(
                13.0280 to 80.0450,
                13.0220 to 80.1250,
                13.0160 to 80.1850,
                13.0185 to 80.2280,
                13.0135 to 80.2620,
                13.0080 to 80.2780,
                12.9990 to 80.2740,
                13.0065 to 80.2540,
                13.0110 to 80.2250,
                13.0085 to 80.1800,
                13.0140 to 80.1220,
                13.0190 to 80.0450
            )
        ),
        OfflineWaterPolygon(
            id = "pallikaranai_marsh_basin",
            label = "Pallikaranai Flood Marsh",
            points = listOf(
                12.9710 to 80.2140,
                12.9680 to 80.2330,
                12.9420 to 80.2380,
                12.9220 to 80.2270,
                12.9260 to 80.2050,
                12.9520 to 80.2040
            )
        ),
        OfflineWaterPolygon(
            id = "krishna_river_channel",
            label = "Krishna River Floodplain",
            points = listOf(
                16.6150 to 80.2950,
                16.5920 to 80.3520,
                16.5840 to 80.4020,
                16.5780 to 80.4680,
                16.5640 to 80.5180,
                16.5440 to 80.5560,
                16.5160 to 80.5880,
                16.5060 to 80.6060,
                16.4840 to 80.6250,
                16.4450 to 80.6650,
                16.3920 to 80.7080,
                16.3220 to 80.7520,
                16.2350 to 80.7980,
                16.1250 to 80.8550,
                16.0100 to 80.9050,
                15.9950 to 80.8880,
                16.1120 to 80.8360,
                16.2220 to 80.7820,
                16.3100 to 80.7350,
                16.3800 to 80.6920,
                16.4320 to 80.6480,
                16.4720 to 80.6110,
                16.4940 to 80.5940,
                16.5040 to 80.5760,
                16.5310 to 80.5420,
                16.5510 to 80.5030,
                16.5660 to 80.4530,
                16.5720 to 80.3880,
                16.5800 to 80.3400,
                16.6020 to 80.2850
            )
        )
    )

    val krishnaRiverPolygons: List<OfflineWaterPolygon> get() = waterPolygons

    val vectorLines: List<OfflineVectorLine> = listOf(
        // Chennai / Guindy - Anna University (10-20 km radius) Waterways & Corridors
        OfflineVectorLine(
            id = "river_adyar_chennai",
            label = "Adyar River",
            type = OfflineVectorLineType.RIVER_KRISHNA,
            minZoom = 8,
            points = listOf(
                13.0230 to 80.0450, // Chembarambakkam outflow
                13.0180 to 80.1250,
                13.0125 to 80.1850, // Nandambakkam
                13.0155 to 80.2140, // Saidapet / Little Mount
                13.0145 to 80.2410, // Kotturpuram
                13.0105 to 80.2750  // Adyar Estuary
            )
        ),
        OfflineVectorLine(
            id = "river_cooum_chennai",
            label = "Cooum River",
            type = OfflineVectorLineType.CANAL,
            minZoom = 10,
            points = listOf(
                13.0760 to 80.1450,
                13.0720 to 80.2050,
                13.0710 to 80.2520,
                13.0660 to 80.2880
            )
        ),
        OfflineVectorLine(
            id = "canal_buckingham_chennai",
            label = "Buckingham Canal",
            type = OfflineVectorLineType.CANAL,
            minZoom = 10,
            points = listOf(
                13.0950 to 80.2810,
                13.0550 to 80.2730,
                13.0120 to 80.2560, // Adyar / Taramani
                12.9760 to 80.2470, // Perungudi
                12.9050 to 80.2320  // Sholinganallur
            )
        ),
        OfflineVectorLine(
            id = "nh48_anna_salai",
            label = "Anna Salai / Mount Rd (NH-48)",
            type = OfflineVectorLineType.NATIONAL_HIGHWAY,
            minZoom = 8,
            points = listOf(
                13.0780 to 80.2740, // Park Town / Central
                13.0520 to 80.2520, // Teynampet
                13.0310 to 80.2380, // Nandanam
                13.0210 to 80.2240, // Saidapet
                13.0125 to 80.2140, // Little Mount
                13.0080 to 80.2060, // Guindy Kathipara
                13.0180 to 80.1750, // Ramapuram
                13.0350 to 80.1480, // Porur
                13.0480 to 80.0950  // Poonamallee
            )
        ),
        OfflineVectorLine(
            id = "nh32_gst_road",
            label = "GST Road (NH-32)",
            type = OfflineVectorLineType.NATIONAL_HIGHWAY,
            minZoom = 8,
            points = listOf(
                13.0080 to 80.2060, // Kathipara Junction
                12.9990 to 80.1940, // St. Thomas Mount / Alandur
                12.9810 to 80.1680, // Meenambakkam / Airport
                12.9660 to 80.1500, // Pallavaram
                12.9510 to 80.1390, // Chromepet
                12.9249 to 80.1000  // Tambaram
            )
        ),
        OfflineVectorLine(
            id = "chennai_sardar_patel_rd",
            label = "Sardar Patel Rd (Guindy - Adyar)",
            type = OfflineVectorLineType.STATE_HIGHWAY,
            minZoom = 9,
            points = listOf(
                13.0080 to 80.2060, // Guindy Kathipara
                13.0095 to 80.2230, // Raj Bhavan / Anna Univ Gate
                13.0068 to 80.2390, // IIT Madras / Gandhi Mandapam
                13.0064 to 80.2575  // Adyar / LB Rd
            )
        ),
        OfflineVectorLine(
            id = "chennai_omr_corridor",
            label = "OMR / Rajiv Gandhi Salai",
            type = OfflineVectorLineType.STATE_HIGHWAY,
            minZoom = 9,
            points = listOf(
                13.0064 to 80.2540, // Madhya Kailash
                12.9920 to 80.2440, // Taramani
                12.9640 to 80.2440, // Perungudi
                12.9400 to 80.2380, // Thoraipakkam
                12.9010 to 80.2279  // Sholinganallur
            )
        ),
        OfflineVectorLine(
            id = "chennai_inner_ring_rd",
            label = "Inner Ring Rd (100 Ft Rd)",
            type = OfflineVectorLineType.STATE_HIGHWAY,
            minZoom = 9,
            points = listOf(
                13.0080 to 80.2060, // Kathipara
                13.0215 to 80.2055, // Ekkatuthangal
                13.0355 to 80.2090, // Ashok Nagar / KK Nagar
                13.0500 to 80.2121, // Vadapalani
                13.0694 to 80.1948, // Koyambedu
                13.0850 to 80.2101  // Anna Nagar
            )
        ),
        OfflineVectorLine(
            id = "chennai_velachery_main_rd",
            label = "Velachery - Medavakkam - Tambaram Rd",
            type = OfflineVectorLineType.ARTERIAL_ROAD,
            minZoom = 10,
            points = listOf(
                13.0125 to 80.2140, // Little Mount
                12.9910 to 80.2175, // Velachery Checkpost
                12.9750 to 80.2210, // Velachery
                12.9500 to 80.2060, // Pallikaranai
                12.9220 to 80.1880, // Medavakkam
                12.9249 to 80.1000  // Tambaram East
            )
        ),
        OfflineVectorLine(
            id = "chennai_ecr_coastal",
            label = "East Coast Rd (ECR Evacuation)",
            type = OfflineVectorLineType.ARTERIAL_ROAD,
            minZoom = 10,
            points = listOf(
                13.0064 to 80.2575, // Adyar LB Rd
                12.9890 to 80.2590, // Thiruvanmiyur
                12.9550 to 80.2590, // Neelankarai
                12.9120 to 80.2510  // Akkarai / Sholinganallur Coast
            )
        ),
        OfflineVectorLine(
            id = "chennai_metro_blue",
            label = "Chennai Metro Blue Line",
            type = OfflineVectorLineType.RAILWAY,
            minZoom = 10,
            points = listOf(
                13.0827 to 80.2707, // Chennai Central
                13.0405 to 80.2440, // Teynampet
                13.0210 to 80.2240, // Saidapet
                13.0080 to 80.2100, // Guindy
                12.9990 to 80.1940, // Alandur
                12.9810 to 80.1680  // Airport
            )
        ),
        // Major Waterways (Guntur-Vijayawada-Amaravati)
        OfflineVectorLine(
            id = "river_krishna_main",
            label = "Krishna River",
            type = OfflineVectorLineType.RIVER_KRISHNA,
            minZoom = 7,
            points = listOf(
                16.6100 to 80.2900,
                16.5860 to 80.3460,
                16.5780 to 80.3950,
                16.5720 to 80.4600,
                16.5570 to 80.5110,
                16.5380 to 80.5490,
                16.5100 to 80.5820,
                16.5000 to 80.6000, // Prakasam Barrage
                16.4780 to 80.6180,
                16.4380 to 80.6560,
                16.3860 to 80.7000,
                16.3160 to 80.7440,
                16.2280 to 80.7900,
                16.1180 to 80.8450,
                16.0020 to 80.8960
            )
        ),
        OfflineVectorLine(
            id = "canal_eluru_bandar",
            label = "Bandar & Eluru Canals",
            type = OfflineVectorLineType.CANAL,
            minZoom = 10,
            points = listOf(
                16.5050 to 80.6050,
                16.5090 to 80.6400,
                16.5030 to 80.6800,
                16.4820 to 80.7180,
                16.4330 to 80.7680,
                16.3670 to 80.8440,
                16.3210 to 80.9640
            )
        ),
        OfflineVectorLine(
            id = "canal_krishna_west",
            label = "Krishna West Main Canal",
            type = OfflineVectorLineType.CANAL,
            minZoom = 10,
            points = listOf(
                16.4940 to 80.6010,
                16.4620 to 80.6090,
                16.4150 to 80.6160,
                16.3320 to 80.6290,
                16.2428 to 80.6400,
                16.1650 to 80.6220,
                16.0670 to 80.5530
            )
        ),
        OfflineVectorLine(
            id = "canal_kondaveeti_vagu",
            label = "Kondaveeti Vagu Stream",
            type = OfflineVectorLineType.CANAL,
            minZoom = 11,
            points = listOf(
                16.3960 to 80.3500,
                16.4300 to 80.4200,
                16.4580 to 80.4850,
                16.4880 to 80.5380,
                16.4980 to 80.5850
            )
        ),

        // National Highways
        OfflineVectorLine(
            id = "nh_16",
            label = "NH-16",
            type = OfflineVectorLineType.NATIONAL_HIGHWAY,
            minZoom = 7,
            points = listOf(
                16.0890 to 80.1670, // Chilakaluripet
                16.2040 to 80.3400, // Prattipadu
                16.2780 to 80.4150,
                16.3067 to 80.4365, // Guntur
                16.3420 to 80.4930, // Pedakakani
                16.3950 to 80.5380, // Nambur
                16.4040 to 80.5570, // Chinakakani
                16.4307 to 80.5680, // Mangalagiri
                16.4650 to 80.6060, // Tadepalli
                16.4997 to 80.6350, // Kanakadurga / Prakasam Bridge East
                16.4997 to 80.6562, // Vijayawada Benz Circle
                16.5190 to 80.6920, // Ramavarappadu
                16.5356 to 80.8020, // Gannavaram
                16.6310 to 80.9640  // Hanuman Junction
            )
        ),
        OfflineVectorLine(
            id = "nh_65",
            label = "NH-65",
            type = OfflineVectorLineType.NATIONAL_HIGHWAY,
            minZoom = 7,
            points = listOf(
                16.7740 to 80.2860, // Nandigama
                16.6850 to 80.3910, // Kanchikacherla
                16.5880 to 80.5250, // Ibrahimpatnam
                16.5440 to 80.5920, // Gollapudi
                16.5180 to 80.6200, // Bhavanipuram
                16.5062 to 80.6480, // Vijayawada Central
                16.4940 to 80.6670, // Patamata
                16.4730 to 80.7130, // Poranki
                16.4620 to 80.7220, // Penamaluru
                16.4330 to 80.7680, // Kankipadu
                16.3670 to 80.8440, // Vuyyuru
                16.3210 to 80.9640  // Pamarru
            )
        ),

        // Amaravati Capital & State Highways
        OfflineVectorLine(
            id = "amaravati_seed_karakatta",
            label = "Amaravati Seed Access / Karakatta Rd",
            type = OfflineVectorLineType.STATE_HIGHWAY,
            minZoom = 9,
            points = listOf(
                16.5020 to 80.6040, // Prakasam Barrage South
                16.4950 to 80.5810, // Undavalli
                16.4980 to 80.5650, // Penumaka
                16.5030 to 80.5560, // Venkatapalem
                16.5290 to 80.5250, // Uddandarayunipalem
                16.5167 to 80.5167, // Velagapudi / AP Secretariat
                16.5260 to 80.5020, // Mandadam
                16.5390 to 80.5110, // Rayapudi
                16.5340 to 80.4640, // Thullur
                16.5730 to 80.3580  // Amaravati Heritage Town
            )
        ),
        OfflineVectorLine(
            id = "sh_guntur_amaravati",
            label = "Guntur - Tadikonda - Thullur - Amaravati Rd",
            type = OfflineVectorLineType.STATE_HIGHWAY,
            minZoom = 9,
            points = listOf(
                16.3067 to 80.4365, // Guntur
                16.3420 to 80.4310, // Gorantla
                16.3770 to 80.4430, // Lam
                16.4160 to 80.4530, // Tadikonda
                16.4660 to 80.4780,
                16.4930 to 80.4890, // Malkapuram
                16.5080 to 80.4870, // Nelapadu
                16.5340 to 80.4640, // Thullur
                16.5730 to 80.3580  // Amaravati
            )
        ),
        OfflineVectorLine(
            id = "sh_mangalagiri_amaravati",
            label = "Mangalagiri - Neerukonda - Velagapudi Rd",
            type = OfflineVectorLineType.ARTERIAL_ROAD,
            minZoom = 10,
            points = listOf(
                16.4307 to 80.5680, // Mangalagiri
                16.4530 to 80.5430, // Nidamarru
                16.4660 to 80.5230, // Kuragallu
                16.4880 to 80.4950, // Ainavolu
                16.5167 to 80.5167  // Velagapudi
            )
        ),
        OfflineVectorLine(
            id = "sh_guntur_tenali",
            label = "Guntur - Pedakakani - Tenali - Repalle Rd",
            type = OfflineVectorLineType.STATE_HIGHWAY,
            minZoom = 9,
            points = listOf(
                16.3067 to 80.4365, // Guntur
                16.3180 to 80.4820,
                16.2920 to 80.5480, // Vejandla
                16.2428 to 80.6400, // Tenali
                16.1650 to 80.7330, // Vemuru
                16.0190 to 80.8290  // Repalle
            )
        ),
        OfflineVectorLine(
            id = "sh_mangalagiri_tenali",
            label = "Mangalagiri - Duggirala - Tenali Rd",
            type = OfflineVectorLineType.ARTERIAL_ROAD,
            minZoom = 10,
            points = listOf(
                16.4307 to 80.5680, // Mangalagiri
                16.4150 to 80.5890, // Pedavadlapudi
                16.3320 to 80.6290, // Duggirala
                16.2428 to 80.6400  // Tenali
            )
        ),
        OfflineVectorLine(
            id = "sh_guntur_ponnur_bapatla",
            label = "Guntur - Chebrolu - Ponnur - Bapatla Rd",
            type = OfflineVectorLineType.STATE_HIGHWAY,
            minZoom = 9,
            points = listOf(
                16.3067 to 80.4365, // Guntur
                16.2780 to 80.4710, // Etukuru
                16.2050 to 80.5250, // Chebrolu
                16.0670 to 80.5530, // Ponnur
                15.9040 to 80.4670  // Bapatla
            )
        ),
        OfflineVectorLine(
            id = "sh_guntur_sattenapalli",
            label = "Guntur - Phirangipuram - Sattenapalli Hwy",
            type = OfflineVectorLineType.STATE_HIGHWAY,
            minZoom = 9,
            points = listOf(
                16.3067 to 80.4365, // Guntur
                16.2990 to 80.3880, // Nallapadu
                16.3290 to 80.3690, // Perecherla
                16.2990 to 80.2640, // Phirangipuram
                16.3960 to 80.1500  // Sattenapalli
            )
        ),
        OfflineVectorLine(
            id = "sh_vja_nuzvid",
            label = "Vijayawada - Nunna - Nuzvid Rd",
            type = OfflineVectorLineType.STATE_HIGHWAY,
            minZoom = 10,
            points = listOf(
                16.5210 to 80.6650, // Gunadala
                16.5650 to 80.6880, // Nunna
                16.6520 to 80.7540, // Agiripalli
                16.7880 to 80.8460  // Nuzvid
            )
        ),
        OfflineVectorLine(
            id = "sh_vja_mylavaram",
            label = "Ibrahimpatnam - Kondapalli - Mylavaram Rd",
            type = OfflineVectorLineType.ARTERIAL_ROAD,
            minZoom = 10,
            points = listOf(
                16.5880 to 80.5250, // Ibrahimpatnam
                16.6180 to 80.5390, // Kondapalli
                16.6950 to 80.5850,
                16.7660 to 80.6380  // Mylavaram
            )
        ),
        OfflineVectorLine(
            id = "sh_vja_avanigadda",
            label = "Vuyyuru - Challapalli - Avanigadda Flood Corridor",
            type = OfflineVectorLineType.ARTERIAL_ROAD,
            minZoom = 10,
            points = listOf(
                16.3670 to 80.8440, // Vuyyuru
                16.2450 to 80.8850,
                16.1170 to 80.9350, // Challapalli
                16.0210 to 80.9190  // Avanigadda
            )
        ),

        // Railway Corridors
        OfflineVectorLine(
            id = "rail_guntur_vja",
            label = "Guntur - Mangalagiri - Vijayawada Rail",
            type = OfflineVectorLineType.RAILWAY,
            minZoom = 10,
            points = listOf(
                16.3005 to 80.4428, // Guntur Jn
                16.3420 to 80.4950,
                16.3950 to 80.5420,
                16.4307 to 80.5680, // Mangalagiri
                16.4720 to 80.6020, // Krishna Canal Jn
                16.5186 to 80.6198  // Vijayawada Jn
            )
        ),
        OfflineVectorLine(
            id = "rail_vja_tenali",
            label = "Vijayawada - Tenali - Chirala Rail",
            type = OfflineVectorLineType.RAILWAY,
            minZoom = 10,
            points = listOf(
                16.5186 to 80.6198, // Vijayawada Jn
                16.4720 to 80.6020, // Krishna Canal Jn
                16.3950 to 80.6180,
                16.3320 to 80.6290, // Duggirala
                16.2428 to 80.6400, // Tenali Jn
                16.0670 to 80.5530  // Ponnur / Nidubrolu
            )
        )
    )

    val places: List<OfflinePlace> = listOf(
        // Guindy / Anna University (10-20 km Chennai Radius) Safe Zones, Hospitals, Rescue Hubs & Localities (100% Offline)
        OfflinePlace(
            id = "shelter_anna_univ",
            name = "Anna University Vivekananda Camp",
            lat = 13.0109,
            lng = 80.2354,
            type = OfflinePlaceType.SHELTER,
            mandalOrDistrict = "Guindy, Chennai",
            details = "Elevated campus auditorium relief camp, clean water, backup generators & triage desk",
            minZoom = 9
        ),
        OfflinePlace(
            id = "shelter_iit_madras",
            name = "IIT Madras Elevated Safe Zone",
            lat = 12.9915,
            lng = 80.2337,
            type = OfflinePlaceType.SHELTER,
            mandalOrDistrict = "Adyar / Guindy, Chennai",
            details = "Forested high-ground campus shelter with medical dispensary, solar power & food",
            minZoom = 9
        ),
        OfflinePlace(
            id = "hosp_king_inst_guindy",
            name = "King Institute & Guindy Multi-Specialty",
            lat = 13.0117,
            lng = 80.2149,
            type = OfflinePlaceType.HOSPITAL,
            mandalOrDistrict = "Guindy, Chennai",
            details = "Government tertiary emergency hospital, ambulance bay & critical care unit",
            minZoom = 9
        ),
        OfflinePlace(
            id = "hub_st_thomas_ndrf",
            name = "St. Thomas Mount NDRF / Army Hub",
            lat = 12.9990,
            lng = 80.1945,
            type = OfflinePlaceType.RESCUE_HUB,
            mandalOrDistrict = "Alandur / Guindy",
            details = "Rapid deployment staging base, flood rescue boats, CSSR teams & helipad access",
            minZoom = 9
        ),
        OfflinePlace(
            id = "hub_tnsdma_chepauk",
            name = "TNSDMA State Emergency Ops Center",
            lat = 13.0630,
            lng = 80.2815,
            type = OfflinePlaceType.RESCUE_HUB,
            mandalOrDistrict = "Chepauk / Triplicane",
            details = "Tamil Nadu State Disaster Management Authority 24x7 Command & Dispatch",
            minZoom = 10
        ),
        OfflinePlace(
            id = "hosp_vhs_adyar",
            name = "VHS Hospital & Adyar Cancer Trauma",
            lat = 12.9970,
            lng = 80.2465,
            type = OfflinePlaceType.HOSPITAL,
            mandalOrDistrict = "Taramani / Adyar",
            details = "24x7 emergency casualty, blood bank & trauma surgical ward on Sardar Patel Rd",
            minZoom = 10
        ),
        OfflinePlace(
            id = "hosp_royapettah",
            name = "Govt Royapettah Hospital",
            lat = 13.0535,
            lng = 80.2640,
            type = OfflinePlaceType.HOSPITAL,
            mandalOrDistrict = "Royapettah, Chennai",
            details = "Major government trauma hospital & disaster casualty receiving center",
            minZoom = 10
        ),
        OfflinePlace(
            id = "hosp_rgggh_central",
            name = "Rajiv Gandhi Govt General Hospital",
            lat = 13.0815,
            lng = 80.2768,
            type = OfflinePlaceType.HOSPITAL,
            mandalOrDistrict = "Park Town / Central Chennai",
            details = "Apex Level-1 Trauma Center, emergency wards & medical relief headquarters",
            minZoom = 9
        ),
        OfflinePlace(
            id = "shelter_velachery_high",
            name = "Velachery High-Ground Relief Center",
            lat = 12.9815,
            lng = 80.2180,
            type = OfflinePlaceType.SHELTER,
            mandalOrDistrict = "Velachery, South Chennai",
            details = "Elevated multi-hall flood relief shelter with boats, food packets & family medical aid",
            minZoom = 10
        ),
        OfflinePlace(
            id = "shelter_tambaram_af",
            name = "Tambaram Evacuation & Air Hub",
            lat = 12.9249,
            lng = 80.1000,
            type = OfflinePlaceType.RESCUE_HUB,
            mandalOrDistrict = "Tambaram, Chennai South",
            details = "Southern staging hub for airlift relief, heavy pumps & regional evacuation",
            minZoom = 10
        ),
        OfflinePlace("loc_guindy", "Guindy", 13.0067, 80.2206, OfflinePlaceType.CITY, "Chennai South", "Industrial estate, Kathipara & Anna University corridor", minZoom = 8),
        OfflinePlace("loc_saidapet", "Saidapet", 13.0213, 80.2231, OfflinePlaceType.TOWN, "Chennai South", "Adyar river bridge & metro transit point", minZoom = 10),
        OfflinePlace("loc_little_mount", "Little Mount", 13.0125, 80.2140, OfflinePlaceType.LANDMARK, "Guindy / Saidapet", "Adyar crossing junction", minZoom = 11),
        OfflinePlace("loc_kotturpuram", "Kotturpuram", 13.0170, 80.2410, OfflinePlaceType.TOWN, "Chennai South", "Anna Centenary Library & Adyar bank", minZoom = 11),
        OfflinePlace("loc_adyar", "Adyar", 13.0012, 80.2565, OfflinePlaceType.TOWN, "Chennai South", "Sardar Patel Rd / LB Rd coastal corridor", minZoom = 10),
        OfflinePlace("loc_taramani", "Taramani", 12.9860, 80.2440, OfflinePlaceType.TOWN, "Chennai South", "OMR Research & Relief Corridor", minZoom = 11),
        OfflinePlace("loc_ekkattuthangal", "Ekkatuthangal", 13.0215, 80.2055, OfflinePlaceType.TOWN, "Guindy West", "Inner Ring Rd bridge zone", minZoom = 11),
        OfflinePlace("loc_alandur", "Alandur", 12.9975, 80.2006, OfflinePlaceType.TOWN, "Chennai South", "Metro interchange & GST Rd junction", minZoom = 10),
        OfflinePlace("loc_nandanam", "Nandanam", 13.0310, 80.2380, OfflinePlaceType.TOWN, "Chennai Central", "Anna Salai arterial node", minZoom = 11),
        OfflinePlace("loc_tnagar", "T. Nagar", 13.0418, 80.2341, OfflinePlaceType.CITY, "Chennai Central", "High-density commercial & residential hub", minZoom = 9),
        OfflinePlace("loc_ashok_nagar", "Ashok Nagar", 13.0355, 80.2110, OfflinePlaceType.TOWN, "Chennai West", "100 Ft Rd high-density zone", minZoom = 11),
        OfflinePlace("loc_vadapalani", "Vadapalani", 13.0500, 80.2121, OfflinePlaceType.TOWN, "Chennai West", "Metro & hospital arterial hub", minZoom = 10),
        OfflinePlace("loc_porur", "Porur", 13.0350, 80.1580, OfflinePlaceType.TOWN, "Chennai West", "Lake catchment & SRMC emergency corridor", minZoom = 10),
        OfflinePlace("loc_pallavaram", "Pallavaram", 12.9675, 80.1491, OfflinePlaceType.TOWN, "Chengalpattu / South Chennai", "GST Rd & Airport south edge", minZoom = 10),
        OfflinePlace("loc_chromepet", "Chromepet", 12.9516, 80.1462, OfflinePlaceType.TOWN, "Chengalpattu / South Chennai", "MIT Campus & GST Rd corridor", minZoom = 11),
        OfflinePlace("loc_perungudi", "Perungudi", 12.9640, 80.2460, OfflinePlaceType.TOWN, "OMR South", "Marsh drainage watch zone", minZoom = 11),
        OfflinePlace("loc_thiruvanmiyur", "Thiruvanmiyur", 12.9830, 80.2590, OfflinePlaceType.TOWN, "ECR / OMR", "Coastal evacuation road junction", minZoom = 11),
        OfflinePlace("loc_sholinganallur", "Sholinganallur", 12.9010, 80.2279, OfflinePlaceType.TOWN, "OMR IT Corridor", "Southern OMR-ECR connector", minZoom = 10),
        OfflinePlace("loc_mylapore", "Mylapore", 13.0368, 80.2676, OfflinePlaceType.TOWN, "Chennai Central", "Coastal residential zone", minZoom = 10),
        OfflinePlace("loc_egmore", "Egmore", 13.0732, 80.2609, OfflinePlaceType.TOWN, "Chennai Central", "Rail terminal & hospital access", minZoom = 10),
        OfflinePlace("loc_anna_nagar", "Anna Nagar", 13.0850, 80.2101, OfflinePlaceType.CITY, "Chennai North-West", "Northern ring road staging hub", minZoom = 9),

        // Major Cities & Towns (Guntur - Vijayawada - Amaravati)
        OfflinePlace("city_vja", "Vijayawada", 16.5062, 80.6480, OfflinePlaceType.CITY, "NTR District HQ", "Major rail/road hub on Krishna River", minZoom = 6),
        OfflinePlace("city_gnt", "Guntur", 16.3067, 80.4365, OfflinePlaceType.CITY, "Guntur District HQ", "District emergency command center", minZoom = 6),
        OfflinePlace("city_amr_cap", "Amaravati (Velagapudi)", 16.5167, 80.5167, OfflinePlaceType.CITY, "AP Capital Region", "Secretariat & State Emergency Operations", minZoom = 8),
        OfflinePlace("town_amr_her", "Amaravati Town", 16.5730, 80.3580, OfflinePlaceType.TOWN, "Palnadu / Amaravati", "Dharanikota & Krishna river bank", minZoom = 9),
        OfflinePlace("town_mgl", "Mangalagiri", 16.4307, 80.5680, OfflinePlaceType.TOWN, "Guntur District", "NH-16 Corridor & AIIMS Hub", minZoom = 9),
        OfflinePlace("town_tdp", "Tadepalli", 16.4650, 80.6060, OfflinePlaceType.TOWN, "Guntur District", "South bank of Prakasam Barrage", minZoom = 10),
        OfflinePlace("town_tnl", "Tenali", 16.2428, 80.6400, OfflinePlaceType.TOWN, "Guntur District", "Major agricultural & rail town", minZoom = 9),
        OfflinePlace("town_thl", "Thullur", 16.5340, 80.4640, OfflinePlaceType.TOWN, "Guntur / Capital Region", "Capital Mandal HQ", minZoom = 10),
        OfflinePlace("town_pon", "Ponnur", 16.0670, 80.5530, OfflinePlaceType.TOWN, "Guntur District", "Southern canal flood zone", minZoom = 10),
        OfflinePlace("town_sat", "Sattenapalli", 16.3960, 80.1500, OfflinePlaceType.TOWN, "Palnadu District", "Western corridor town", minZoom = 9),
        OfflinePlace("town_gnv", "Gannavaram", 16.5356, 80.8020, OfflinePlaceType.TOWN, "Krishna District", "Airport & NH-16 East", minZoom = 10),
        OfflinePlace("town_vuy", "Vuyyuru", 16.3670, 80.8440, OfflinePlaceType.TOWN, "Krishna District", "NH-65 & Canal junction", minZoom = 10),
        OfflinePlace("town_ibp", "Ibrahimpatnam", 16.5880, 80.5250, OfflinePlaceType.TOWN, "NTR District", "NH-65 & Krishna upstream bank", minZoom = 10),
        OfflinePlace("town_nnd", "Nandigama", 16.7740, 80.2860, OfflinePlaceType.TOWN, "NTR District", "NH-65 NW approach", minZoom = 9),
        OfflinePlace("town_chl", "Chilakaluripet", 16.0890, 80.1670, OfflinePlaceType.TOWN, "Palnadu District", "NH-16 SW approach", minZoom = 9),
        OfflinePlace("town_rpl", "Repalle", 16.0190, 80.8290, OfflinePlaceType.TOWN, "Bapatla District", "Coastal delta town", minZoom = 9),
        OfflinePlace("town_avg", "Avanigadda", 16.0210, 80.9190, OfflinePlaceType.TOWN, "Krishna District", "Diviseema flood & cyclone zone", minZoom = 9),

        // Villages & Mandals in Guntur - Amaravati - Vijayawada
        OfflinePlace("vil_undavalli", "Undavalli", 16.4950, 80.5810, OfflinePlaceType.VILLAGE, "Tadepalli Mandal", "Riverfront / Prakasam Barrage caves", minZoom = 11),
        OfflinePlace("vil_penumaka", "Penumaka", 16.4980, 80.5650, OfflinePlaceType.VILLAGE, "Tadepalli Mandal", "Karakatta flood bund village", minZoom = 11),
        OfflinePlace("vil_venkatapalem", "Venkatapalem", 16.5030, 80.5560, OfflinePlaceType.VILLAGE, "Thullur Mandal", "Seed Access Road village", minZoom = 11),
        OfflinePlace("vil_uddand", "Uddandarayunipalem", 16.5290, 80.5250, OfflinePlaceType.VILLAGE, "Thullur Mandal", "Riverfront flood-watch village", minZoom = 11),
        OfflinePlace("vil_mandadam", "Mandadam", 16.5260, 80.5020, OfflinePlaceType.VILLAGE, "Thullur Mandal", "Near Secretariat / Seed Access Rd", minZoom = 11),
        OfflinePlace("vil_rayapudi", "Rayapudi", 16.5390, 80.5110, OfflinePlaceType.VILLAGE, "Thullur Mandal", "Krishna South Bank village", minZoom = 11),
        OfflinePlace("vil_malkapuram", "Malkapuram", 16.4930, 80.4890, OfflinePlaceType.VILLAGE, "Thullur Mandal", "Guntur-Velagapudi road", minZoom = 11),
        OfflinePlace("vil_nelapadu", "Nelapadu", 16.5080, 80.4870, OfflinePlaceType.VILLAGE, "Thullur Mandal", "High Court zone / Amaravati", minZoom = 11),
        OfflinePlace("vil_sakhamuru", "Sakhamuru", 16.4840, 80.4660, OfflinePlaceType.VILLAGE, "Thullur Mandal", "Amaravati central village", minZoom = 12),
        OfflinePlace("vil_ainavolu", "Ainavolu", 16.4880, 80.4950, OfflinePlaceType.VILLAGE, "Thullur Mandal", "Near VIT-AP University", minZoom = 12),
        OfflinePlace("vil_kuragallu", "Kuragallu", 16.4660, 80.5230, OfflinePlaceType.VILLAGE, "Mangalagiri Mandal", "Neerukonda-Velagapudi corridor", minZoom = 11),
        OfflinePlace("vil_neerukonda", "Neerukonda", 16.4620, 80.5060, OfflinePlaceType.VILLAGE, "Mangalagiri Mandal", "Hillock / SRM campus area", minZoom = 11),
        OfflinePlace("vil_nidamarru", "Nidamarru", 16.4530, 80.5430, OfflinePlaceType.VILLAGE, "Mangalagiri Mandal", "Kondaveeti Vagu crossing", minZoom = 11),
        OfflinePlace("vil_pedavadlapudi", "Pedavadlapudi", 16.4150, 80.5890, OfflinePlaceType.VILLAGE, "Mangalagiri Mandal", "Mangalagiri-Tenali road", minZoom = 11),
        OfflinePlace("vil_atmakur", "Atmakur", 16.4150, 80.5520, OfflinePlaceType.VILLAGE, "Mangalagiri Mandal", "Near NH-16 & Kaza", minZoom = 12),
        OfflinePlace("vil_chinakakani", "Chinakakani", 16.4040, 80.5570, OfflinePlaceType.VILLAGE, "Mangalagiri Mandal", "NH-16 medical corridor", minZoom = 11),
        OfflinePlace("vil_nambur", "Nambur", 16.3950, 80.5380, OfflinePlaceType.VILLAGE, "Pedakakani Mandal", "Near ANU & NH-16", minZoom = 11),
        OfflinePlace("vil_kaza", "Kaza", 16.3850, 80.5450, OfflinePlaceType.VILLAGE, "Mangalagiri Mandal", "NH-16 Toll Plaza", minZoom = 11),
        OfflinePlace("vil_tadikonda", "Tadikonda", 16.4160, 80.4530, OfflinePlaceType.VILLAGE, "Tadikonda Mandal", "Guntur-Amaravati SH", minZoom = 11),
        OfflinePlace("vil_lam", "Lam", 16.3770, 80.4430, OfflinePlaceType.VILLAGE, "Tadikonda Mandal", "Agri Research Station / Guntur North", minZoom = 11),
        OfflinePlace("vil_gorantla", "Gorantla", 16.3420, 80.4310, OfflinePlaceType.VILLAGE, "Guntur Urban/Rural", "Inner Ring Road North", minZoom = 11),
        OfflinePlace("vil_pedakakani", "Pedakakani", 16.3420, 80.4930, OfflinePlaceType.VILLAGE, "Pedakakani Mandal", "NH-16 / Tenali Bypass", minZoom = 11),
        OfflinePlace("vil_etukuru", "Etukuru", 16.2780, 80.4710, OfflinePlaceType.VILLAGE, "Guntur Rural", "Guntur South / Ponnur Road", minZoom = 11),
        OfflinePlace("vil_perecherla", "Perecherla", 16.3290, 80.3690, OfflinePlaceType.VILLAGE, "Medikonduru Mandal", "Guntur West / Quarry Rd", minZoom = 11),
        OfflinePlace("vil_nallapadu", "Nallapadu", 16.2990, 80.3880, OfflinePlaceType.VILLAGE, "Guntur Rural", "Rail Junction West", minZoom = 11),
        OfflinePlace("vil_prattipadu", "Prattipadu", 16.2040, 80.3400, OfflinePlaceType.VILLAGE, "Prattipadu Mandal", "NH-16 South of Guntur", minZoom = 11),
        OfflinePlace("vil_chebrolu", "Chebrolu", 16.2050, 80.5250, OfflinePlaceType.VILLAGE, "Chebrolu Mandal", "Guntur-Ponnur corridor", minZoom = 11),
        OfflinePlace("vil_duggirala", "Duggirala", 16.3320, 80.6290, OfflinePlaceType.VILLAGE, "Duggirala Mandal", "Krishna West Canal junction", minZoom = 11),
        OfflinePlace("vil_kollipara", "Kollipara", 16.2860, 80.7030, OfflinePlaceType.VILLAGE, "Kollipara Mandal", "Krishna River South Bank", minZoom = 11),
        OfflinePlace("vil_vemuru", "Vemuru", 16.1650, 80.7330, OfflinePlaceType.VILLAGE, "Vemuru Mandal", "Tenali-Repalle low-lying zone", minZoom = 11),
        OfflinePlace("vil_phirangipuram", "Phirangipuram", 16.2990, 80.2640, OfflinePlaceType.VILLAGE, "Phirangipuram Mandal", "Guntur-Sattenapalli Rd", minZoom = 11),
        OfflinePlace("vil_gollapudi", "Gollapudi", 16.5440, 80.5920, OfflinePlaceType.VILLAGE, "Vijayawada Rural", "NH-65 West Gateway", minZoom = 11),
        OfflinePlace("vil_kondapalli", "Kondapalli", 16.6180, 80.5390, OfflinePlaceType.VILLAGE, "Ibrahimpatnam Mandal", "Hill & Industrial zone", minZoom = 11),
        OfflinePlace("vil_nunna", "Nunna", 16.5650, 80.6880, OfflinePlaceType.VILLAGE, "Vijayawada Rural", "Nuzvid road flood-watch", minZoom = 11),
        OfflinePlace("vil_gunadala", "Gunadala", 16.5210, 80.6650, OfflinePlaceType.VILLAGE, "Vijayawada Urban", "Eluru Rd / Railway corridor", minZoom = 11),
        OfflinePlace("vil_patamata", "Patamata", 16.4940, 80.6670, OfflinePlaceType.VILLAGE, "Vijayawada Urban", "Benz Circle / Bandar Rd", minZoom = 11),
        OfflinePlace("vil_kanuru", "Kanuru", 16.4980, 80.6920, OfflinePlaceType.VILLAGE, "Penamaluru Mandal", "Vijayawada East Bypass", minZoom = 11),
        OfflinePlace("vil_poranki", "Poranki", 16.4730, 80.7130, OfflinePlaceType.VILLAGE, "Penamaluru Mandal", "Bandar Rd East", minZoom = 11),
        OfflinePlace("vil_penamaluru", "Penamaluru", 16.4620, 80.7220, OfflinePlaceType.VILLAGE, "Penamaluru Mandal", "Mandal HQ / Flood relief area", minZoom = 11),
        OfflinePlace("vil_kankipadu", "Kankipadu", 16.4330, 80.7680, OfflinePlaceType.VILLAGE, "Kankipadu Mandal", "NH-65 / Canal road", minZoom = 11),
        OfflinePlace("vil_kanchikacherla", "Kanchikacherla", 16.6850, 80.3910, OfflinePlaceType.VILLAGE, "NTR District", "NH-65 Munneru crossing", minZoom = 10),
        OfflinePlace("vil_mylavaram", "Mylavaram", 16.7660, 80.6380, OfflinePlaceType.VILLAGE, "NTR District", "Northern Mandal HQ", minZoom = 10),
        OfflinePlace("vil_nuzvid", "Nuzvid", 16.7880, 80.8460, OfflinePlaceType.TOWN, "Eluru District", "NE upland evacuation town", minZoom = 9),
        OfflinePlace("vil_challapalli", "Challapalli", 16.1170, 80.9350, OfflinePlaceType.VILLAGE, "Krishna District", "Delta flood staging town", minZoom = 10),

        // Hospitals, Safe Shelters & Rescue Hubs (Available 100% Offline)
        OfflinePlace(
            id = "hosp_aiims_mgl",
            name = "AIIMS Mangalagiri (Trauma)",
            lat = 16.4188,
            lng = 80.5692,
            type = OfflinePlaceType.HOSPITAL,
            mandalOrDistrict = "Mangalagiri, Guntur",
            details = "Tertiary emergency trauma & critical care center, NH-16",
            minZoom = 9
        ),
        OfflinePlace(
            id = "hosp_ggh_guntur",
            name = "GGH Guntur Hospital",
            lat = 16.3025,
            lng = 80.4408,
            type = OfflinePlaceType.HOSPITAL,
            mandalOrDistrict = "Guntur City",
            details = "Government General Hospital, emergency casualty & ambulance bay",
            minZoom = 9
        ),
        OfflinePlace(
            id = "hosp_ggh_vja",
            name = "GGH Vijayawada Hospital",
            lat = 16.5174,
            lng = 80.6728,
            type = OfflinePlaceType.HOSPITAL,
            mandalOrDistrict = "Vijayawada",
            details = "Government General Hospital & disaster medical triage",
            minZoom = 9
        ),
        OfflinePlace(
            id = "hosp_manipal_tdp",
            name = "Manipal Hospital Tadepalli",
            lat = 16.4810,
            lng = 80.6085,
            type = OfflinePlaceType.HOSPITAL,
            mandalOrDistrict = "Tadepalli",
            details = "Emergency trauma care near Prakasam Barrage",
            minZoom = 10
        ),
        OfflinePlace(
            id = "hosp_tenali_dist",
            name = "Tenali District Hospital",
            lat = 16.2400,
            lng = 80.6460,
            type = OfflinePlaceType.HOSPITAL,
            mandalOrDistrict = "Tenali",
            details = "Sub-district emergency & maternal care hospital",
            minZoom = 10
        ),
        OfflinePlace(
            id = "shelter_anu",
            name = "Acharya Nagarjuna Univ Camp",
            lat = 16.3765,
            lng = 80.5266,
            type = OfflinePlaceType.SHELTER,
            mandalOrDistrict = "Nambur, NH-16",
            details = "High-ground campus shelter, food, drinking water, medical desk",
            minZoom = 10
        ),
        OfflinePlace(
            id = "shelter_klu",
            name = "KL University Relief Shelter",
            lat = 16.4419,
            lng = 80.6226,
            type = OfflinePlaceType.SHELTER,
            mandalOrDistrict = "Vaddeswaram",
            details = "Elevated multi-building shelter, power backup & water",
            minZoom = 10
        ),
        OfflinePlace(
            id = "shelter_vitap",
            name = "VIT-AP Amaravati Safe Camp",
            lat = 16.4960,
            lng = 80.4990,
            type = OfflinePlaceType.SHELTER,
            mandalOrDistrict = "Inavolu, Amaravati",
            details = "Amaravati flood-safe relief shelter & helipad access",
            minZoom = 10
        ),
        OfflinePlace(
            id = "hub_ndrf_10bn",
            name = "NDRF 10th Bn Base",
            lat = 16.5350,
            lng = 80.8350,
            type = OfflinePlaceType.RESCUE_HUB,
            mandalOrDistrict = "Kondapavuluru / Gannavaram",
            details = "National Disaster Response Force boats, CSSR & flood rescue",
            minZoom = 9
        ),
        OfflinePlace(
            id = "hub_prakasam_barrage",
            name = "Prakasam Barrage Control",
            lat = 16.5060,
            lng = 80.6050,
            type = OfflinePlaceType.RESCUE_HUB,
            mandalOrDistrict = "Vijayawada - Undavalli",
            details = "Krishna flood monitoring & SDRF boat staging hub",
            minZoom = 9
        ),
        OfflinePlace(
            id = "hub_sdma_velagapudi",
            name = "AP SDMA Command (Velagapudi)",
            lat = 16.5167,
            lng = 80.5167,
            type = OfflinePlaceType.RESCUE_HUB,
            mandalOrDistrict = "Amaravati",
            details = "State Disaster Management Authority Emergency Operations",
            minZoom = 10
        ),
        OfflinePlace(
            id = "hub_vja_airport",
            name = "Vijayawada Airport Relief Hub",
            lat = 16.5304,
            lng = 80.7968,
            type = OfflinePlaceType.RESCUE_HUB,
            mandalOrDistrict = "Gannavaram",
            details = "Air evacuation & relief supply staging base",
            minZoom = 10
        )
    )

    fun nearestPlaceLabel(lat: Double, lng: Double, maxKm: Double = 60.0): String? {
        if (lat == 0.0 && lng == 0.0) return null
        val nearest = places.minByOrNull { GeoMath.haversineKm(lat, lng, it.lat, it.lng) } ?: return null
        val km = GeoMath.haversineKm(lat, lng, nearest.lat, nearest.lng)
        if (km > maxKm) return null
        return if (km < 0.6) {
            "Near ${nearest.name}, ${nearest.mandalOrDistrict} (Offline Atlas)"
        } else {
            "~${String.format(Locale.US, "%.1f", km)} km from ${nearest.name}, ${nearest.mandalOrDistrict}"
        }
    }

    fun offlineRegionalShelters(nearLat: Double? = null, nearLng: Double? = null): List<SafeShelter> {
        val raw = places.filter {
            it.type == OfflinePlaceType.HOSPITAL ||
                it.type == OfflinePlaceType.SHELTER ||
                it.type == OfflinePlaceType.RESCUE_HUB
        }
        val ordered = if (nearLat != null && nearLng != null && (nearLat != 0.0 || nearLng != 0.0)) {
            raw.sortedBy { GeoMath.haversineKm(nearLat, nearLng, it.lat, it.lng) }
        } else {
            raw
        }
        return ordered.map { p ->
            val cat = when (p.type) {
                OfflinePlaceType.HOSPITAL -> "HOSPITAL"
                OfflinePlaceType.SHELTER -> "RELIEF_CAMP"
                OfflinePlaceType.RESCUE_HUB -> "EVACUATION_CENTER"
                else -> "SHELTER"
            }
            SafeShelter(
                id = "offline_${p.id}",
                name = p.name,
                category = cat,
                address = "${p.mandalOrDistrict} (Offline Regional Atlas)",
                latitude = p.lat,
                longitude = p.lng,
                capacity = if (p.type == OfflinePlaceType.SHELTER) 500L else 250L,
                occupancy = 0L,
                operationalStatus = "OPEN",
                facilities = p.details,
                verified = true
            )
        }
    }
}
