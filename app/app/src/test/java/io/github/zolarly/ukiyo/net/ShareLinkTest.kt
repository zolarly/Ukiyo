package io.github.zolarly.ukiyo.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareLinkTest {
    private val token = "AbCdEfGhIjKlMnOpQrSt-_"
    private val origin = "https://zolarly.site"

    @Test
    fun appLinksUseTheConfiguredHttpsOrigin() {
        for (url in listOf("$origin/s/$token", "http://zolarly.site/s/$token?from=chat#preview")) {
            assertEquals(ShareLink(origin, token), parseAppLink(url, origin))
        }
        val custom = "https://files.example.com:8443"
        assertEquals(ShareLink(custom, token), parseAppLink("$custom/s/$token", custom))
    }

    @Test
    fun appLinksOnlyOpenSharePagesOnTheDeclaredHost() {
        for (url in listOf(
            "$origin/", "$origin/ukiyo.apk", "$origin/s/$token/0?ticket=abc", "$origin/s/$token/open",
            "$origin/s/${token.drop(1)}", "$origin/s/${token}X", "$origin/s/${token.drop(1)}!",
            "https://zolarly.site.example.com/s/$token", "$origin:8443/s/$token",
            "https://other.example/?next=$origin/s/$token", "$origin/s/bad?next=$origin/s/$token",
            "https://8.148.94.53/s/$token", "分享 $origin/s/$token",
        )) {
            assertNull(url, parseAppLink(url, origin))
        }
    }

    @Test
    fun upgradeAndOldChatLinksUseTheSameHttpsServer() {
        for (old in listOf(
            "http://8.148.94.53", "https://8.148.94.53", "http://8.148.94.53:80",
            "http://zolarly.site", "https://www.zolarly.site:443", "HTTP://WWW.ZOLARLY.SITE", origin,
        )) {
            assertEquals(origin, serverOrigin(" $old/ "))
            assertEquals("$origin/api/shares/$token", findShareLink("分享 $old/s/$token")?.apiUrl)
            assertEquals("$origin/s/$token", ShareLink(serverOrigin(old), token).url)
        }
    }

    @Test
    fun preservesDownloadPathAndTicket() {
        val suffix = "/s/$token/0?ticket=abc%2B123&inline#preview"
        assertEquals(origin + suffix, canonicalUkiyoUrl("https://8.148.94.53$suffix"))
    }

    @Test
    fun otherServersAreNotRewritten() {
        for (server in listOf(
            "https://zolarly.site.example.com", "https://8.148.94.53.example.com",
            "https://files.example.com", "http://192.168.1.100:8090", "https://zolarly.site:8443",
        )) {
            assertEquals(server, serverOrigin(server))
            val url = "$server/s/$token?next=http://8.148.94.53"
            assertEquals(url, canonicalUkiyoUrl(url))
        }
    }

    @Test
    fun findsLinkInsideChatText() {
        assertEquals(
            ShareLink("http://192.168.1.100:8090", token),
            findShareLink("给你发了照片 http://192.168.1.100:8090/s/$token 24小时有效"),
        )
    }

    @Test
    fun stopsAtChinesePunctuation() {
        assertEquals(ShareLink("https://ukiyo.example.com", token), findShareLink("https://ukiyo.example.com/s/$token。"))
    }

    @Test
    fun acceptsTicketedPageLink() {
        assertEquals(token, findShareLink("https://ukiyo.example.com/s/$token?ticket=abc")?.token)
    }

    @Test
    fun rejectsWrongTokenLength() {
        assertNull(findShareLink("https://ukiyo.example.com/s/${token.drop(1)}"))
        assertNull(findShareLink("https://ukiyo.example.com/s/${token}x"))
    }

    @Test
    fun rejectsTextWithoutLink() {
        assertNull(findShareLink("今晚吃什么"))
    }

    @Test
    fun apiUrl() {
        assertEquals("http://h:8090/api/shares/$token", ShareLink("http://h:8090", token).apiUrl)
    }
}
