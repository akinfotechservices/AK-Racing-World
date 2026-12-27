package com.example.core.catalog

import androidx.compose.ui.graphics.Color
import com.example.core.model.AchievementDef
import com.example.core.model.AppLanguage
import com.example.core.model.GameWorld
import com.example.core.model.VehicleDef
import com.example.core.model.VehicleSkin

object WorldCatalog {

    fun worldTitle(world: GameWorld, lang: AppLanguage): String = when (world) {
        GameWorld.HIGHWAY -> if (lang == AppLanguage.HI) "इंडियन हाईवे रेसर" else "Indian Highway Racer"
        GameWorld.STUNT -> if (lang == AppLanguage.HI) "बाइक स्टंट चैलेंज" else "Bike Stunt Challenge"
        GameWorld.OFFROAD -> if (lang == AppLanguage.HI) "ऑफरोड एडवेंचर इंडिया" else "Offroad Adventure India"
        GameWorld.RAILWAY -> if (lang == AppLanguage.HI) "इंडियन रेलवे एडवेंचर" else "Indian Railway Adventure"
        GameWorld.ISLAND -> if (lang == AppLanguage.HI) "एडवेंचर आइलैंड रेसिंग" else "Adventure Island Racing"
    }

    fun worldSubtitle(world: GameWorld, lang: AppLanguage): String = when (world) {
        GameWorld.HIGHWAY -> if (lang == AppLanguage.HI) "लेन बदलो, ट्रैफिक चीरो, हाई-स्पीड रेस" else "4-Lane Traffic • Day, Night & Monsoon"
        GameWorld.STUNT -> if (lang == AppLanguage.HI) "फ्लिप्स, रैम्प्स और परफेक्ट लैंडिंग" else "Flips, Loops, Air Combos & Balance"
        GameWorld.OFFROAD -> if (lang == AppLanguage.HI) "हिमालय चढ़ाई, कीचड़ और फ्यूल रणनीति" else "4x4 Climb, Mud Pits & Fuel Control"
        GameWorld.RAILWAY -> if (lang == AppLanguage.HI) "सिग्नल, स्टेशन स्टॉप और एक्सप्रेस टाइमटेबल" else "Signals, Braking & Station Precision"
        GameWorld.ISLAND -> if (lang == AppLanguage.HI) "खज़ाना खोजो और AI बग्गी को हराओ" else "Treasure Trails, Boosts & AI Buggy Race"
    }

    val vehicles: List<VehicleDef> = listOf(
        // World 1 - Highway Cars
        VehicleDef("hw_swift", 1, "Deccan GT", "डेक्कन जीटी", "Street Coupe", "स्ट्रीट कूपे", 0, 1, 0.72f, 0.74f, 0.68f, 0.65f, 0xFFFF5722, 0xFFFFFFFF),
        VehicleDef("hw_vajra", 1, "Vajra RS", "वज्र आरएस", "Turbo Sedan", "टर्बो सेडान", 1800, 3, 0.84f, 0.82f, 0.78f, 0.80f, 0xFF00D8F5, 0xFF0E1B2B),
        VehicleDef("hw_maharaja", 1, "Apex Garuda", "एपेक्स गरुड़", "Hyper GT", "हाइपर जीटी", 4800, 8, 0.96f, 0.93f, 0.90f, 0.95f, 0xFFFFC93C, 0xFFFF3B5C),
        // World 2 - Stunt Bikes
        VehicleDef("st_pulse", 2, "StreetSpark 300", "स्ट्रीटस्पार्क 300", "Stunt Bike", "स्टंट बाइक", 0, 1, 0.70f, 0.78f, 0.72f, 0.70f, 0xFF00D8F5, 0xFFFF7A1A),
        VehicleDef("st_blaze", 2, "Agni Moto X", "अग्नि मोटो एक्स", "Freestyle MX", "फ्रीस्टाइल एमएक्स", 1600, 2, 0.82f, 0.88f, 0.80f, 0.84f, 0xFFFF7A1A, 0xFF121927),
        VehicleDef("st_phantom", 2, "Vayu SuperR", "वायु सुपरआर", "Pro Superbike", "प्रो सुपरबाइक", 4200, 7, 0.95f, 0.96f, 0.90f, 0.94f, 0xFFB366FF, 0xFF00D8F5),
        // World 3 - Offroad 4x4
        VehicleDef("of_thar", 3, "Himalaya 4x4", "हिमालय 4x4", "Trail Jeep", "ट्रेल जीप", 0, 1, 0.68f, 0.74f, 0.76f, 0.66f, 0xFF27C97E, 0xFFFF7A1A),
        VehicleDef("of_yodha", 3, "Yodha Crawler", "योद्धा क्रॉलर", "Mud Truck", "मड ट्रक", 2000, 4, 0.78f, 0.84f, 0.86f, 0.78f, 0xFF6B8E23, 0xFFFFC93C),
        VehicleDef("of_sherpa", 3, "Everest Beast", "एवरेस्ट बीस्ट", "Apex 4x4", "एपेक्स 4x4", 5000, 10, 0.92f, 0.94f, 0.94f, 0.92f, 0xFFFF5722, 0xFF27C97E),
        // World 4 - Locomotives
        VehicleDef("rl_jan", 4, "Jan Express", "जन एक्सप्रेस", "Electric Loco", "इलेक्ट्रिक लोको", 0, 1, 0.70f, 0.70f, 0.76f, 0.64f, 0xFF3E8BFF, 0xFFFF7A1A),
        VehicleDef("rl_vande", 4, "Tejas Bullet", "तेजस बुलेट", "High-Speed", "हाई-स्पीड", 2400, 5, 0.86f, 0.84f, 0.88f, 0.82f, 0xFFF3F6FC, 0xFF3E8BFF),
        VehicleDef("rl_rajdhani", 4, "Bharat Titan", "भारत टाइटन", "Apex Express", "एपेक्स एक्सप्रेस", 5600, 12, 0.96f, 0.92f, 0.95f, 0.90f, 0xFFFF3B5C, 0xFFFFC93C),
        // World 5 - Island Buggies
        VehicleDef("is_dune", 5, "Coral Buggy", "कोरल बग्गी", "Beach Racer", "बीच रेसर", 0, 1, 0.74f, 0.76f, 0.70f, 0.72f, 0xFFFFC93C, 0xFF00D8F5),
        VehicleDef("is_monsoon", 5, "Lagoon Viper", "लैगून वाइपर", "Rally Buggy", "रैली बग्गी", 2200, 4, 0.85f, 0.86f, 0.82f, 0.86f, 0xFF12D88A, 0xFFFFC93C),
        VehicleDef("is_solaris", 5, "Volcano King", "वॉल्केनो किंग", "Island Apex", "आइलैंड एपेक्स", 5400, 11, 0.97f, 0.95f, 0.92f, 0.96f, 0xFFFF3B5C, 0xFF00D8F5)
    )

    val skins: List<VehicleSkin> = listOf(
        VehicleSkin("stock", "Factory Gloss", "फैक्ट्री ग्लॉस", Color(0xFFFF7A1A), Color(0xFFFFFFFF), 0),
        VehicleSkin("midnight", "Midnight Cyan", "मिडनाइट सियान", Color(0xFF0F2A44), Color(0xFF00D8F5), 25),
        VehicleSkin("tiranga", "Tricolor Pulse", "तिरंगा पल्स", Color(0xFFFF7A1A), Color(0xFF12D88A), 40),
        VehicleSkin("gold", "Maharaja Gold", "महाराजा गोल्ड", Color(0xFFFFC93C), Color(0xFF172133), 65),
        VehicleSkin("crimson", "Redline Carbon", "रेडलाइन कार्बन", Color(0xFFFF3B5C), Color(0xFF00D8F5), 50)
    )

    val achievements: List<AchievementDef> = listOf(
        AchievementDef("first_win", "First Chequered Flag", "पहली जीत", "Complete your first mission in any world.", "किसी भी वर्ल्ड में पहला मिशन पूरा करें।", 300, 10, 1, "global"),
        AchievementDef("star_10", "Rising Star", "उभरता सितारा", "Earn 10 total stars across worlds.", "कुल 10 स्टार जीतें।", 500, 15, 10, "global"),
        AchievementDef("star_50", "Horizon Master", "क्षितिज मास्टर", "Earn 50 total stars across worlds.", "कुल 50 स्टार जीतें।", 1200, 35, 50, "global"),
        AchievementDef("hw_ace", "Expressway Ace", "एक्सप्रेसवे ऐस", "Clear 5 Indian Highway Racer levels.", "हाईवे रेसर में 5 लेवल पूरे करें।", 600, 15, 5, "w1"),
        AchievementDef("st_king", "Gravity Defier", "गुरुत्वाकर्षण विजेता", "Clear 5 Bike Stunt Challenge levels.", "बाइक स्टंट में 5 लेवल पूरे करें।", 600, 15, 5, "w2"),
        AchievementDef("of_boss", "Mountain Conqueror", "पर्वत विजेता", "Clear 5 Offroad Adventure levels.", "ऑफरोड में 5 लेवल पूरे करें।", 600, 15, 5, "w3"),
        AchievementDef("rl_pilot", "Express Pilot", "एक्सप्रेस पायलट", "Clear 5 Indian Railway levels.", "रेलवे में 5 लेवल पूरे करें।", 600, 15, 5, "w4"),
        AchievementDef("is_hunter", "Treasure Hunter", "खज़ाना शिकारी", "Clear 5 Adventure Island levels.", "आइलैंड में 5 लेवल पूरे करें।", 600, 15, 5, "w5"),
        AchievementDef("collector_5", "Garage Builder", "गैराज निर्माता", "Own 5 or more vehicles.", "5 या अधिक वाहन अनलॉक करें।", 800, 20, 5, "garage"),
        AchievementDef("level_10", "Pro Racer", "प्रो रेसर", "Reach Global Player Level 10.", "ग्लोबल लेवल 10 तक पहुंचें।", 1000, 30, 10, "global"),
        AchievementDef("all_worlds", "World Explorer", "वर्ल्ड एक्सप्लोरर", "Complete at least 1 level in all 5 worlds.", "सभी 5 वर्ल्ड्स में कम से कम 1 लेवल जीतें।", 1500, 45, 5, "global"),
        AchievementDef("upgrades_5", "Tuned to Win", "परफेक्ट ट्यूनिंग", "Upgrade vehicle stats 5 times.", "गैराज में 5 बार अपग्रेड करें।", 500, 15, 5, "garage")
    )

    fun vehiclesForWorld(worldId: Int): List<VehicleDef> = vehicles.filter { it.worldId == worldId }
    fun defaultVehicleForWorld(worldId: Int): VehicleDef = vehicles.first { it.worldId == worldId }
    fun findVehicle(id: String): VehicleDef = vehicles.firstOrNull { it.id == id } ?: vehicles.first()
    fun findSkin(id: String): VehicleSkin = skins.firstOrNull { it.id == id } ?: skins.first()
}
