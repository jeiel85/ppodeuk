package com.jeiel85.ppodeuk.shop

import android.app.Activity
import com.badlogic.gdx.Gdx
import com.jeiel85.ppodeuk.view.Trade

/** The ads and the shop as the game sees them. The game runs on a thread of its own: what it asks is done on the main one, and answers are handed back to the game's. */
class Counter(private val activity: Activity, private val shop: PlayShop, private val ads: PlayAds) : Trade {
    init { ads.start() }
    override val free get() = shop.free
    override val ready get() = ads.hasGift
    private fun main(what: () -> Unit) = activity.runOnUiThread(what)
    override fun watch(then: (Boolean) -> Unit) = main { ads.watch { got -> Gdx.app.postRunnable { then(got) } } }
    override fun finished() = main { ads.finished() }
    override fun between(then: () -> Unit) = main { ads.between { Gdx.app.postRunnable(then) } }
    override val offer get() = when (val o = shop.offer) {
        Offer.Asking -> "값을 알아보는 중"; is Offer.Open -> o.price; Offer.Waiting -> "결제를 기다리는 중"; Offer.Owned -> "샀어요"
        is Offer.Closed -> when (o.why) { Why.NoPlay -> "Play 결제를 쓸 수 없어요"; Why.NotOnSale -> "아직 팔지 않아요"; Why.NoAnswer -> "Play에 닿지 못했어요" }
    }
    override val open get() = shop.offer is Offer.Open
    override fun buy() = main { shop.buy(activity) }
    override fun restore() = main { shop.ask() }
}
