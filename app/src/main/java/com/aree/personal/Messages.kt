package com.aree.personal

private val GYM = listOf(
    "Hasnain gym ka time ho gaya ab bahane nahi 😒",
    "Chalo sahab aaj bhi apni consistency dikhani hai",
    "Mujhe excuses nahi chahiye warm-up shuru karo",
    "Itni susti kyun hai Hasnain workout tumhara intezar kar raha hai 🙄",
    "Aaj apni strength aur technique par focus karna",
    "Gym miss karne ka plan to nahi hai na sahab",
    "Bas aaj ka session complete karo phir araam se baithna",
)
private val ROUTINE = listOf(
    "Hasnain ab apne routine par focus karo",
    "Sahab phone side par rakho aur kaam shuru karo 🙄",
    "Aaj ke goals bhool to nahi gaye",
    "Itni susti achi nahi chalo kaam par lago",
    "Apna schedule follow karna hai samjhe",
    "Kaam ke saath apna khayal bhi rakhna",
    "Aaj ka din waste nahi karna Hasnain",
)
private val SABAQ = listOf(
    "Hasnain sabaq yaad karne ka waqt ho gaya",
    "Sahab revision kar lo baad mein bahane nahi chalenge",
    "Aaj apna sabaq achi tarah tayyar karna",
    "Hifz par tawajju do aur dil laga kar parho",
    "Hasnain manzil revise karna mat bhoolna",
    "Ilm ke liye mehnat bhi zaroori hai sahab",
    "Chalo ab madarsa ke liye tayyar ho jao",
)
private val WAKE = listOf(
    "Hasnain uth jao subah ho gayi 😒",
    "Sahab alarm band karke dobara mat sona",
    "Chalo ab neend poori hui uth jao",
    "Naya din hai aur naye kaam tumhara intezar kar rahe hain",
    "Itni dair tak sona zaroori tha kya 🙄",
    "Utho aur apne din ka aaghaz Allah ke naam se karo",
    "Hasnain sahab uth jao warna reminder dobara aayega",
)
private val SLEEP = listOf(
    "Bas ab phone band karo aur so jao 😒",
    "Hasnain neend poori karna bhi zaroori hai",
    "Kal Fajr ke liye jaldi sona hai sahab",
    "Itni raat tak jagne ka kya faida 🙄",
    "Apna khayal rakho aur waqt par soya karo",
    "Aaj ke liye bas ab araam karo",
    "Good night Hasnain kal ka din behtar banana hai ✨",
)
private val NAMAZ = mapOf(
    "Fajr" to listOf(
        "Hasnain Fajr ka waqt ho gaya uth jao",
        "Sahab ab neend chhoro aur wuzu kar lo",
        "Fajr miss nahi karni samjhe 😒",
        "Allah ke samne hazir hone ka waqt hai",
        "Chalo Hasnain aaj din ki shuruaat namaz se karo",
        "Itni susti kyun Fajr ka waqt hai sahab",
        "Uth jao aur apne Rab ko yaad karo",
    ),
    "Zuhr" to listOf(
        "Hasnain Zuhr ka waqt ho gaya",
        "Sahab kaam rok kar namaz parh lo",
        "Phone baad mein pehle Zuhr 🙄",
        "Zuhr ko apni routine ka hissa banana hai",
        "Hasnain wuzu kar lo namaz ka waqt hai",
        "Duniya ke kaam chalte rahenge pehle namaz",
        "Chalo sahab Zuhr ada kar lo",
    ),
    "Asr" to listOf(
        "Hasnain Asr ka waqt ho gaya",
        "Sahab ab susti chhoro aur wuzu karo",
        "Asr miss nahi karni samjhe 😒",
        "Apne kaam se thora waqt nikaal lo",
        "Hasnain namaz ka waqt nikalne mat dena",
        "Phone rakh do aur Asr ada kar lo",
        "Chalo sahab Allah ko yaad karne ka waqt hai",
    ),
    "Maghrib" to listOf(
        "Hasnain Maghrib ka waqt ho gaya",
        "Sahab jaldi karo Maghrib ka waqt kam hota hai",
        "Abhi tak namaz nahi parhi 🙄",
        "Chalo phone band karo aur wuzu shuru",
        "Maghrib ko delay mat karna Hasnain",
        "Aaj bhi Maghrib waqt par ada karni hai",
        "Sahab uth jao Allah ko yaad kar lo",
    ),
    "Isha" to listOf(
        "Hasnain Isha ka waqt ho gaya",
        "Din khatam karne se pehle Isha ada kar lo",
        "Phone rakh do aur wuzu kar lo sahab",
        "Isha miss nahi karni samjhe 😒",
        "Allah se apne liye aur apno ke liye dua karna",
        "Hasnain aaj ki aakhri namaz bhi waqt par parh lo",
        "Chalo sahab Isha ada karo phir araam karna",
    ),
)

/** Ready-made messages, used when a reminder has none of its own. */
fun presetMessages(category: String, title: String): List<String> = when (category) {
    "Gym" -> GYM
    "Daily Routine" -> ROUTINE
    "Madarsa", "Hifz" -> SABAQ
    "Wake-up" -> WAKE
    "Sleep" -> SLEEP
    "Namaz" -> NAMAZ.entries.firstOrNull { title.contains(it.key, ignoreCase = true) }?.value.orEmpty()
    else -> emptyList()
}
