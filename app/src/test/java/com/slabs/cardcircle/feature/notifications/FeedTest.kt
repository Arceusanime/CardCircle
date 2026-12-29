package com.slabs.cardcircle.feature.notifications

import com.google.firebase.Timestamp
import com.slabs.cardcircle.navigation.Destination
import org.junit.Assert.assertEquals
import org.junit.Test

class FeedTest {
    @Test fun unreadIsIndependentOfPendingInvitations() {
        val item = Notice("a","accepted","id","Friends","actor", Timestamp(0,0),true)
        val feed = Feed(items = listOf(item,item.copy(id = "b",kind = "invited",unread = false)))
        assertEquals(1,feed.unread)
        assertEquals(0,feed.copy(items = feed.items.map { it.copy(unread = false) }).unread)
        assertEquals(2,feed.items.size)
    }
    @Test fun routesFollowEventType() {
        for(kind in listOf("accepted","declined","left")) assertEquals(Destination.Circles,noticeDestination(kind))
        for(kind in listOf("invited","cancelled")) assertEquals(Destination.Requests,noticeDestination(kind))
        for(kind in listOf("removed","revoked")) assertEquals(Destination.Joined,noticeDestination(kind))
        for(kind in listOf("shared","unshared")) assertEquals(Destination.Shared,noticeDestination(kind))
        assertEquals(Destination.Expired,noticeDestination("expired"))
    }
}
