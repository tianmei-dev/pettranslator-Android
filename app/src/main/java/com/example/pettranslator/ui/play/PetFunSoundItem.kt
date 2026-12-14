package com.example.pettranslator.ui.play

import com.example.pettranslator.domain.PetType

/** UI catalogue only; no audio asset or player state is implied. */
data class PetFunSoundItem(val id: String, val petType: PetType, val title: String,
    val subtitle: String, val icon: FunSoundIcon)
enum class FunSoundIcon {
    Call, Sit, Paw, Praise, Meal,
    Unhappy, Confused, Hungry, PlayWithMe, Angry, FindMom, Fight,
    Who, GoAway, Hurt, Sad, Yummy, Comfort,
}
object PetFunSoundCatalog {
    fun items(pet: PetType): List<PetFunSoundItem> = when (pet) {
        PetType.Cat -> catItems
        PetType.Dog -> dogItems
    }

    private val catItems = listOf(
        PetFunSoundItem("cat_call", PetType.Cat, "快来", "召唤它到你身边", FunSoundIcon.Call),
        PetFunSoundItem("cat_praise", PetType.Cat, "夸夸我", "给它满满的夸奖与鼓励", FunSoundIcon.Praise),
        PetFunSoundItem("cat_sit", PetType.Cat, "坐下", "引导它乖乖坐下", FunSoundIcon.Sit),
        PetFunSoundItem("cat_paw", PetType.Cat, "握手", "和它友好互动，击掌握手", FunSoundIcon.Paw),
        PetFunSoundItem("cat_meal", PetType.Cat, "开饭啦", "呼唤它来吃饭", FunSoundIcon.Meal),
        PetFunSoundItem("cat_unhappy", PetType.Cat, "不开心", "听听它委屈的小情绪", FunSoundIcon.Unhappy),
        PetFunSoundItem("cat_confused", PetType.Cat, "怎么了", "回应它困惑的叫声", FunSoundIcon.Confused),
        PetFunSoundItem("cat_hungry", PetType.Cat, "饿了", "表达想吃饭的信号", FunSoundIcon.Hungry),
        PetFunSoundItem("cat_play", PetType.Cat, "和我玩", "邀请你一起互动玩耍", FunSoundIcon.PlayWithMe),
        PetFunSoundItem("cat_angry", PetType.Cat, "很生气", "宣泄它此刻的小脾气", FunSoundIcon.Angry),
        PetFunSoundItem("cat_mom", PetType.Cat, "找妈妈", "发出想被陪伴的呼唤", FunSoundIcon.FindMom),
        PetFunSoundItem("cat_fight", PetType.Cat, "打架", "模拟紧张对峙的叫声", FunSoundIcon.Fight),
    )

    private val dogItems = listOf(
        PetFunSoundItem("dog_call", PetType.Dog, "快来", "召唤它到你身边", FunSoundIcon.Call),
        PetFunSoundItem("dog_praise", PetType.Dog, "夸夸你", "给它一点温柔鼓励", FunSoundIcon.Praise),
        PetFunSoundItem("dog_sit", PetType.Dog, "坐下", "引导它乖乖坐下", FunSoundIcon.Sit),
        PetFunSoundItem("dog_paw", PetType.Dog, "握手", "和它友好互动，击掌握手", FunSoundIcon.Paw),
        PetFunSoundItem("dog_meal", PetType.Dog, "开饭啦", "呼唤它来吃饭", FunSoundIcon.Meal),
        PetFunSoundItem("dog_who", PetType.Dog, "你是谁", "好奇地打探来人是谁", FunSoundIcon.Who),
        PetFunSoundItem("dog_goaway", PetType.Dog, "你走开", "表达想保持距离的态度", FunSoundIcon.GoAway),
        PetFunSoundItem("dog_hurt", PetType.Dog, "痛痛痛", "喊出不适想被关注", FunSoundIcon.Hurt),
        PetFunSoundItem("dog_sad", PetType.Dog, "好委屈", "诉说委屈想被理解", FunSoundIcon.Sad),
        PetFunSoundItem("dog_yummy", PetType.Dog, "好吃好吃", "表达吃到美味的开心", FunSoundIcon.Yummy),
        PetFunSoundItem("dog_angry", PetType.Dog, "生气了", "宣泄此刻的小脾气", FunSoundIcon.Angry),
        PetFunSoundItem("dog_comfort", PetType.Dog, "求安慰", "希望得到轻柔安抚", FunSoundIcon.Comfort),
    )
}

/** Fixed preview assignments. These clips are species samples without command semantics. */
internal object PetFunPreviewCatalog {
    val audioIdsBySoundId = mapOf(
        "cat_call" to "cat_continuous_01",
        "cat_sit" to "cat_continuous_03",
        "cat_paw" to "cat_continuous_06",
        "cat_praise" to "cat_continuous_09",
        "cat_meal" to "cat_continuous_04",
        "cat_unhappy" to "cat_continuous_10",
        "cat_confused" to "cat_continuous_11",
        "cat_hungry" to "cat_continuous_12",
        "cat_play" to "cat_continuous_13",
        "cat_angry" to "cat_continuous_16",
        "cat_mom" to "cat_continuous_15",
        "cat_fight" to "cat_continuous_14",
        "dog_call" to "dog_continuous_01",
        "dog_sit" to "dog_continuous_02",
        "dog_paw" to "dog_continuous_03",
        "dog_praise" to "dog_continuous_04",
        "dog_meal" to "dog_continuous_05",
        "dog_who" to "dog_continuous_06",
        "dog_goaway" to "dog_continuous_07",
        "dog_hurt" to "dog_continuous_08",
        "dog_sad" to "dog_continuous_09",
        "dog_yummy" to "dog_continuous_10",
        "dog_angry" to "dog_continuous_11",
        "dog_comfort" to "dog_continuous_12",
    )
}
