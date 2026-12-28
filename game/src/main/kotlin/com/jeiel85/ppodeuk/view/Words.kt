package com.jeiel85.ppodeuk.view

import com.jeiel85.ppodeuk.core.Gear
import com.jeiel85.ppodeuk.core.Goal
import com.jeiel85.ppodeuk.core.Guest
import com.jeiel85.ppodeuk.core.Place as House
import com.jeiel85.ppodeuk.core.Towel
import com.jeiel85.ppodeuk.core.Trick

/** What things are called and what they do. */
object Words {
    fun goal(g: Goal) = when (g) {
        Goal.WASH_3 -> "손님 ${g.need}명 씻기기"; Goal.SHINE_1 -> "손님 뽀득하게 닦기"; Goal.SHINE_6 -> "한 번 나와서 뽀득 ${g.need}명"; Goal.ROW_2, Goal.ROW_4, Goal.ROW_8, Goal.ROW_12 -> "${g.need}명 이어서 뽀득"; Goal.CRUST_10, Goal.CRUST_200 -> "딱지 ${g.need}조각 떼기"
        Goal.DAY_1 -> "하루 장사 마치기"; Goal.DAY_2, Goal.DAY_3, Goal.DAY_4, Goal.DAY_5, Goal.DAY_7 -> "${g.need}일째까지 마치기"; Goal.FLEA_4, Goal.FLEA_30 -> "벼룩 ${g.need}마리 잡기"; Goal.FAST_1 -> "빠르게 뽀득 닦기"; Goal.FAST_3 -> "한 번 나와서 빠르게 뽀득 ${g.need}명"
        Goal.GREAT_1 -> "때밀이 신공 쓰기"; Goal.GREAT_3 -> "한 번 나와서 때밀이 신공 ${g.need}번"; Goal.DOG_2 -> "삽살개 ${g.need}마리 뽀득하게"; Goal.CALM_1 -> "고양이를 웃기지 않고 뽀득하게"; Goal.BOSS_1 -> "하루의 마지막 손님 뽀득하게"
        Goal.KINDS_7, Goal.KINDS_10 -> "손님 ${g.need}가지 뽀득하게"; Goal.WHOLE_1 -> "하루 네 명 모두 뽀득하게"; Goal.WHOLE_3 -> "한 번 나와서 모두 뽀득한 날 ${g.need}번"; Goal.SCORE_15000, Goal.SCORE_60000 -> "한 번 나와서 ${commas(g.need)}점"
    }
    fun name(p: House) = when (p) { House.TOWN -> "동네 목욕탕"; House.SPRING -> "노천탕"; House.KILN -> "찜질방"; House.SEA -> "용궁 대중탕" }
    fun name(g: Guest) = when (g) { Guest.PIG -> "돼지"; Guest.DOG -> "삽살개"; Guest.CAT -> "고양이"; Guest.TORTOISE -> "거북"; Guest.RACCOON -> "너구리"; Guest.HIPPO -> "하마"; Guest.GOBLIN -> "도깨비"; Guest.OCTOPUS -> "문어"; Guest.TIGER -> "호랑이"; Guest.STONE -> "돌하르방"; Guest.WHALE -> "고래"; Guest.DRAGON -> "용" }
    fun note(g: Guest) = when (g) { Guest.PIG -> "진흙이 말라붙었어요"; Guest.DOG -> "털 속에 벼룩이 살아요"; Guest.CAT -> "간지럼을 많이 타요"; Guest.TORTOISE -> "등딱지에 딱지가 앉았어요"; Guest.RACCOON -> "굴뚝에서 놀다 왔어요"; Guest.HIPPO -> "닦을 데가 넓어요"; Guest.GOBLIN -> "언제 씻었는지 몰라요"; Guest.OCTOPUS -> "먹물을 뒤집어썼어요"; Guest.TIGER -> "백 년 만에 내려왔어요"; Guest.STONE -> "온몸이 이끼와 딱지예요"; Guest.WHALE -> "따개비 자국이 깊어요"; Guest.DRAGON -> "천 년 묵은 때예요" }
    fun name(t: Trick) = when (t) { Trick.TOWEL -> "넓은 때수건"; Trick.SOAP -> "비누"; Trick.BRUSH -> "돌솔"; Trick.ARM -> "팔 힘"; Trick.BUCKET -> "큰 바가지"; Trick.MILK -> "바나나우유"; Trick.EGG -> "구운 달걀"; Trick.TILES -> "두꺼운 타일"; Trick.FEATHER -> "깃털 손"; Trick.DUCK -> "오리"; Trick.STEAM -> "김"; Trick.REGULARS -> "단골" }
    fun effect(t: Trick) = when (t) {
        Trick.TOWEL -> "한 번에 더 넓게 닦여요"; Trick.SOAP -> "거품이 빨리 나고 찌든 때가 잘 빠져요"; Trick.BRUSH -> "딱지가 빨리 깨져요"; Trick.ARM -> "때가 더 빨리 벗겨져요"; Trick.BUCKET -> "헹굴 때 조금 남은 때도 씻겨 가요"; Trick.MILK -> "손님마다 동전을 더 줘요"
        Trick.EGG -> "뽀득하게 닦으면 물이 더 데워져요"; Trick.TILES -> "물이 천천히 식어요"; Trick.FEATHER -> "간지럼 타는 곳을 더 오래 문질러도 돼요"; Trick.DUCK -> "오리가 돌아다니며 같이 닦아요"; Trick.STEAM -> "때밀이 신공이 더 오래가요"; Trick.REGULARS -> "이어서 뽀득하면 점수가 더 불어나요"
    }
    fun name(g: Gear) = when (g) { Gear.BOILER -> "보일러"; Gear.ARM -> "고무장갑"; Gear.RADIO -> "라디오"; Gear.START -> "삼색등"; Gear.PURSE -> "동전 지갑" }
    fun effect(g: Gear, n: Int) = when (g) { Gear.BOILER -> "물이 ${7 * n}% 천천히 식어요"; Gear.ARM -> "때가 ${6 * n}% 빨리 벗겨져요"; Gear.RADIO -> "때밀이 신공이 ${30 * n}% 찬 채로 시작해요"; Gear.START -> "재주 ${n}개를 배운 채로 시작해요"; Gear.PURSE -> "끝나고 받는 동전이 ${20 * n}% 늘어요" }
    fun name(t: Towel) = when (t) { Towel.GREEN -> "초록 때수건"; Towel.GOURD -> "수세미"; Towel.STONE -> "속돌 장갑"; Towel.PINK -> "왕 때수건"; Towel.MITT -> "권투 장갑"; Towel.GOLD -> "비단 때수건" }
    fun effect(t: Towel) = t.trick?.let { "'${name(it)}'${if (last(name(it))) "을" else "를"} 배운 채로 시작해요" } ?: "처음부터 쓰던 것"
    /** Whether a word ends in a consonant. */
    private fun last(s: String) = s.last().let { it in '가'..'힣' && (it - '가') % 28 != 0 }
}
