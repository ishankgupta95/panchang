package io.github.ishankgupta95.panchang.internal.i18n;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GENERATED FILE: do not edit. Written from `source/ts/src/i18n/en.ts` by
 * `bash generate/tables/tables.sh`.
 */
public final class En {
    private En() {}

    public static final PanchangTranslations EN = new PanchangTranslations(
        List.of(
            "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashthi", "Saptami",
            "Ashtami", "Navami", "Dashami", "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi"
        ),
        List.of(
            "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra", "Punarvasu",
            "Pushya", "Ashlesha", "Magha", "Purva Phalguni", "Uttara Phalguni", "Hasta", "Chitra",
            "Swati", "Vishakha", "Anuradha", "Jyeshtha", "Mula", "Purva Ashadha", "Uttara Ashadha",
            "Shravana", "Dhanishtha", "Shatabhisha", "Purva Bhadrapada", "Uttara Bhadrapada",
            "Revati"
        ),
        List.of(
            "Vishkambha", "Priti", "Ayushmana", "Saubhagya", "Shobhana", "Atiganda", "Sukarma",
            "Dhriti", "Shula", "Ganda", "Vriddhi", "Dhruva", "Vyaghata", "Harshana", "Vajra",
            "Siddhi", "Vyatipata", "Variyan", "Parigha", "Shiva", "Siddha", "Sadhya", "Shubha",
            "Shukla", "Brahma", "Indra", "Vaidhriti"
        ),
        new PanchangTranslations.KaranaNames(
            List.of("Bava", "Balava", "Kaulava", "Taitila", "Gara", "Vanija", "Vishti"),
            List.of("Kimstughna", "Shakuni", "Chatushpada", "Naga")
        ),
        List.of(
            new PanchangTranslations.VaraName("Raviwara", "Ravi"),
            new PanchangTranslations.VaraName("Somawara", "Soma"),
            new PanchangTranslations.VaraName("Mangalawara", "Mangal"),
            new PanchangTranslations.VaraName("Budhawara", "Budh"),
            new PanchangTranslations.VaraName("Guruwara", "Guru"),
            new PanchangTranslations.VaraName("Shukrawara", "Shukra"),
            new PanchangTranslations.VaraName("Shaniwara", "Shani")
        ),
        new PanchangTranslations.PakshaNames("Shukla", "Krishna"),
        List.of(
            "Mesha", "Vrishabha", "Mithuna", "Karka", "Simha", "Kanya", "Tula", "Vrischika",
            "Dhanus", "Makara", "Kumbha", "Meena"
        ),
        List.of(
            "Chaitra", "Vaishakha", "Jyeshtha", "Ashadha", "Shravana", "Bhadrapada", "Ashwina",
            "Kartika", "Margashirsha", "Pausha", "Magha", "Phalguna"
        ),
        List.of("Udveg", "Char", "Labh", "Amrit", "Kaal", "Shubh", "Rog"),
        List.of("Udyog", "Amrit", "Roga", "Laabh", "Shubh", "Kaal", "Dhan", "Chal"),
        List.of(
            "Rudra", "Uraga", "Mitra", "Pitara", "Vasu", "Ambu", "Vishwedeva", "Vidhi", "Brahma",
            "Indra", "Indragni", "Daitya", "Varuna", "Aryama", "Bhaga", "Ishwara", "Ajaikapada",
            "Ahirbudhnya", "Pusha", "Ashwini", "Yama", "Agni", "Brahma", "Chandra", "Aditi",
            "Brihaspati", "Vishnu", "Surya", "Tvashta", "Samirana"
        ),
        List.of("Sun", "Venus", "Mercury", "Moon", "Saturn", "Jupiter", "Mars"),
        new PanchangTranslations.SpecialYogaNames(
            "Amrit Siddhi Yoga", "Sarvartha Siddhi Yoga", "Ravi Pushya Yoga", "Guru Pushya Yoga",
            "Dwipushkar Yoga", "Tripushkar Yoga", "Jwalamukhi Yoga", "Aadal Yoga", "Vidaal Yoga",
            "Ravi Yoga"
        ),
        List.of(
            "Ananda", "Kaladanda", "Dhumra", "Prajapati", "Saumya", "Dhwanksha", "Dhwaja",
            "Shrivatsa", "Vajra", "Mudgara", "Chhatra", "Maitra", "Manasa", "Padma", "Lumba",
            "Utpaata", "Mrityu", "Kana", "Siddhi", "Shubha", "Amrita", "Musala", "Gada", "Matanga",
            "Raksha", "Charma", "Sthira", "Vardhamana"
        ),
        new PanchangTranslations.ChandraBalamNames("Shubha", "Ashubha"),
        new PanchangTranslations.TarabalaNames(
            "Janma", "Sampat", "Vipat", "Kshema", "Pratyari", "Sadhaka", "Vadha", "Mitra",
            "Ati-Mitra"
        ),
        new PanchangTranslations.QualityNames("Auspicious", "Inauspicious", "Neutral"),
        new PanchangTranslations.BhadraLocationNames("Earth", "Heaven", "Paatal"),
        new PanchangTranslations.PanchakaTypeNames(
            "Roga Panchaka", "Raja Panchaka", "Agni Panchaka", "Chora Panchaka", "Mrityu Panchaka",
            "Samanya Panchaka"
        ),
        new PanchangTranslations.EclipseTranslations(
            "{subtype} {kind} eclipse: {percent}% obscuration, {visibility}.",
            new PanchangTranslations.EclipseKindNames("solar", "lunar"),
            new PanchangTranslations.EclipseSubtypeNames("Partial", "Total", "Annular", "Penumbral"),
            new PanchangTranslations.EclipseVisibilityNames(
                "visible from location", "not visible from location"
            )
        ),
        festivalNames(),
        new PanchangTranslations.MiscNames(
            "Purnima", "Amavasya", "Adhika", "Ekadashi", "Pradosha Vrata", "Sankranti"
        )
    );

    private static Map<String, String> festivalNames() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("ugadi", "Ugadi");
        map.put("rama_navami", "Rama Navami");
        map.put("hanuman_jayanti", "Hanuman Jayanti");
        map.put("akshaya_tritiya", "Akshaya Tritiya");
        map.put("parashurama_jayanti", "Parashurama Jayanti");
        map.put("guru_purnima", "Guru Purnima");
        map.put("nag_panchami", "Nag Panchami");
        map.put("raksha_bandhan", "Raksha Bandhan");
        map.put("krishna_janmashtami", "Krishna Janmashtami");
        map.put("ganesh_chaturthi", "Ganesh Chaturthi");
        map.put("anant_chaturdashi", "Anant Chaturdashi");
        map.put("navaratri", "Sharad Navaratri");
        map.put("durga_ashtami", "Durga Ashtami");
        map.put("maha_navami", "Maha Navami");
        map.put("dussehra", "Dussehra");
        map.put("sharad_purnima", "Sharad Purnima");
        map.put("karva_chauth", "Karva Chauth");
        map.put("dhanteras", "Dhanteras");
        map.put("narak_chaturdashi", "Narak Chaturdashi");
        map.put("diwali", "Diwali");
        map.put("vasant_panchami", "Vasant Panchami");
        map.put("maha_shivaratri", "Maha Shivaratri");
        map.put("holika_dahan", "Holika Dahan");
        map.put("holi", "Holi");
        map.put("mahalaya_amavasya", "Mahalaya Amavasya");
        map.put("kartika_purnima", "Kartika Purnima");
        map.put("sankashti_chaturthi", "Sankashti Chaturthi");
        map.put("onam", "Thiru Onam");
        map.put("smarta_ekadashi", "Smarta Ekadashi");
        map.put("vaishnava_ekadashi", "Vaishnava Ekadashi");
        map.put("ekadashi_kamada", "Kamada Ekadashi");
        map.put("ekadashi_papamochani", "Papamochani Ekadashi");
        map.put("ekadashi_mohini", "Mohini Ekadashi");
        map.put("ekadashi_varuthini", "Varuthini Ekadashi");
        map.put("ekadashi_nirjala", "Nirjala Ekadashi");
        map.put("ekadashi_apara", "Apara Ekadashi");
        map.put("ekadashi_devshayani", "Devshayani Ekadashi");
        map.put("ekadashi_yogini", "Yogini Ekadashi");
        map.put("ekadashi_putrada", "Putrada (Pavitra) Ekadashi");
        map.put("ekadashi_kamika", "Kamika Ekadashi");
        map.put("ekadashi_parivartini", "Parivartini Ekadashi");
        map.put("ekadashi_aja", "Aja Ekadashi");
        map.put("ekadashi_pashankusha", "Pashankusha Ekadashi");
        map.put("ekadashi_indira", "Indira Ekadashi");
        map.put("ekadashi_prabodhini", "Prabodhini (Devutthana) Ekadashi");
        map.put("ekadashi_rama", "Rama Ekadashi");
        map.put("ekadashi_mokshada", "Mokshada Ekadashi");
        map.put("ekadashi_utpanna", "Utpanna Ekadashi");
        map.put("ekadashi_pausha_putrada", "Pausha Putrada Ekadashi");
        map.put("ekadashi_saphala", "Saphala Ekadashi");
        map.put("ekadashi_jaya", "Jaya Ekadashi");
        map.put("ekadashi_shattila", "Shattila Ekadashi");
        map.put("ekadashi_amalaki", "Amalaki Ekadashi");
        map.put("ekadashi_vijaya", "Vijaya Ekadashi");
        map.put("ekadashi_padmini", "Padmini Ekadashi");
        map.put("ekadashi_parama", "Parama Ekadashi");
        map.put("ravi_pradosha", "Ravi Pradosha");
        map.put("som_pradosha", "Som Pradosha");
        map.put("bhauma_pradosha", "Bhauma Pradosha");
        map.put("saumya_pradosha", "Saumya Pradosha");
        map.put("guru_pradosha", "Guru Pradosha");
        map.put("bhrigu_pradosha", "Bhrigu Pradosha");
        map.put("shani_pradosha", "Shani Pradosha");
        map.put("baisakhi", "Baisakhi");
        map.put("vishu", "Vishu");
        map.put("pohela_boishakh", "Pohela Boishakh");
        map.put("puthandu", "Puthandu");
        map.put("bohag_bihu", "Bohag Bihu");
        map.put("makar_sankranti", "Makar Sankranti");
        map.put("pongal", "Pongal");
        map.put("uttarayan", "Uttarayan");
        map.put("magh_bihu", "Magh Bihu");
        map.put("ayyappa_makara_jyothi", "Ayyappa Makara Jyothi");
        map.put("dakshinayana", "Dakshinayana");
        map.put("raja_sankranti", "Raja Sankranti");
        map.put("raja_pahili", "Pahili Raja");
        map.put("raja_basi", "Basi Raja");
        map.put("harela", "Harela");
        map.put("singh_sankranti", "Singh Sankranti");
        map.put("sair", "Sair");
        map.put("kati_bihu", "Kati Bihu");
        map.put("lohri", "Lohri");
        map.put("gudi_padwa", "Gudi Padwa");
        map.put("gangaur", "Gangaur");
        map.put("karaga", "Karaga");
        map.put("bonalu", "Bonalu");
        map.put("hariyali_teej", "Hariyali Teej");
        map.put("kajari_teej", "Kajari Teej");
        map.put("hartalika_teej", "Hartalika Teej");
        map.put("govardhan_puja", "Govardhan Puja");
        map.put("bhai_dooj", "Bhai Dooj");
        map.put("phagli", "Phagli");
        map.put("jagannath_rath_yatra", "Jagannath Rath Yatra");
        map.put("varamahalakshmi", "Varamahalakshmi Vratam");
        map.put("bathukamma_start", "Bathukamma: Engili Pula");
        map.put("bathukamma_saddula", "Bathukamma: Saddula");
        map.put("ayudha_puja", "Ayudha Puja");
        map.put("chhath_nahay_khay", "Chhath: Nahay Khay");
        map.put("chhath_kharna", "Chhath: Kharna");
        map.put("chhath_sandhya_arghya", "Chhath: Sandhya Arghya");
        map.put("chhath_usha_arghya", "Chhath: Usha Arghya");
        map.put("vat_savitri_amavasya", "Vat Savitri (Amavasya)");
        map.put("vat_savitri_purnima", "Vat Savitri (Purnima)");
        map.put("yajur_upakarma", "Yajur Upakarma (Avani Avittam)");
        map.put("rig_upakarma", "Rig Upakarma");
        map.put("sama_upakarma", "Sama Upakarma");
        map.put("masik_shivaratri", "Masik Shivaratri");
        map.put("vinayaka_chaturthi", "Vinayaka Chaturthi");
        map.put("masik_karthigai", "Masik Karthigai");
        map.put("karthigai_deepam", "Karthigai Deepam");
        map.put("ravi_pushya", "Ravi Pushya");
        map.put("guru_pushya", "Guru Pushya");
        map.put("shravan_somvar", "Shravan Somvar");
        map.put("mangala_gauri", "Mangala Gauri Vrat");
        map.put("kartik_somvar", "Kartik Somvar");
        map.put("magha_shanivar", "Magha Shanivar");
        map.put("surya_grahan", "Surya Grahan (Solar Eclipse)");
        map.put("chandra_grahan", "Chandra Grahan (Lunar Eclipse)");
        map.put("desc_ekadashi_viddha_vaishnava_next", "Dashami-viddha: Smarta fast observed today; Vaishnava fast next day (Dwadashi).");
        map.put("desc_ekadashi_viddha_vaishnava_today", "Dashami-viddha Ekadashi: Vaishnava fast observed today (Dwadashi).");
        map.put("desc_ekadashi_vriddha_dwadashi_next", "Vriddha Dwadashi: Smarta fast observed today; Vaishnava fast next day (Dwadashi).");
        map.put("desc_ekadashi_vriddha_dwadashi_vaishnava", "Vriddha Dwadashi: Vaishnava fast observed today; the Smarta fast was yesterday.");
        map.put("desc_purnimanta_krishna_paksha", "Purnimanta: {masa} Krishna Paksha");
        map.put("desc_bhadra_observe_after", "Observe after Bhadra ends at {time}");
        return Collections.unmodifiableMap(map);
    }
}
