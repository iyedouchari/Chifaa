package com.example.chifaa

import com.example.chifaa.data.published
import com.example.chifaa.data.today
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PublicationTest {
    private fun article(id:String="A") = JSONObject()
        .put("content_id",id).put("language","French")
        .put("approval_status","Clinically approved")
        .put("review_date","2020-01-01").put("expiry_date",today())

    @Test fun inclusiveExpiry() {
        val item=article()
        assertEquals(listOf(item),published(listOf(item)))
    }
    @Test fun invalidOrExpired() {
        for (date in listOf("2021-01-01","2099-02-30","null","")) {
            assertTrue(published(listOf(article().put("expiry_date",date))).isEmpty())
        }
        assertTrue(published(listOf(article().put("review_date",JSONObject.NULL))).isEmpty())
    }
    @Test fun eligibility() {
        assertTrue(published(listOf(article().put("approval_status","Draft"),
            article().put("language","unknown"))).isEmpty())
    }
    @Test fun arabic() {
        assertEquals(2, published(listOf(article().put("language","MSA"), article("B").put("language","Darija"))).size)
    }
    @Test fun replacement() {
        val old=article().put("superseded_by","B")
        val next=article("B")
        assertEquals(listOf(next),published(listOf(old,next)))
    }
}