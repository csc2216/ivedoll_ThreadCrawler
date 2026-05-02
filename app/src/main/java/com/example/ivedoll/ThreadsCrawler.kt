package com.example.ivedoll

import android.util.Log
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder

class ThreadsCrawler {
    private val client = OkHttpClient()

    data class PostInfo(val id: String, val text: String, val username: String)

    // 新增的自動反查 ID 功能：自動把 @帳號名 轉換成 Threads 的內部隱藏數字 ID
    private fun resolveUserId(username: String): String? {
        try {
            val request = Request.Builder()
                .url("https://www.threads.net/@$username")
                .addHeader("cookie", "ig_did=315E69DE-E202-47F9-A63B-EF9D23DB3583; mid=aScjewALAAHG0h2y0qbwin7nqSn7; ps_l=1; ps_n=1; dpr=1.5; csrftoken=DeXozfPzURpR2Dx5QoxYvwV8iOTqdj3a; ds_user_id=65415776860; sessionid=65415776860%3As1MurMSigfPEXm%3A8%3AAYiXeN0eYdTPW7XGqy9FqUdhrbt_VDPeU9V2y65iKA")
                .addHeader("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return null
            val html = response.body?.string() ?: return null

            // 使用正規表達式找出隱藏在網頁原始碼裡的 user_id
            val match = Regex(""""user_id":"(\d+)"""").find(html)
            return match?.groupValues?.get(1)
        } catch (e: Exception) {
            Log.e("ThreadsCrawler", "無法解析帳號 ID: $username", e)
            return null
        }
    }

    // 升級版：可以傳入「指定帳號」與「多個關鍵字清單」
    fun fetchTargetPosts(targetAccount: String, keywords: List<String>): List<PostInfo> {
        val resultList = mutableListOf<PostInfo>()
        try {
            // 自動轉換 ID
            val resolvedUserId = resolveUserId(targetAccount)
            if (resolvedUserId == null) {
                Log.e("ThreadsCrawler", "❌ 找不到 $targetAccount 的內部 ID")
                return resultList
            }

            val variablesJson = JsonObject().apply {
                addProperty("after", null as String?)
                addProperty("allow_page_info_for_lox_user", false)
                addProperty("before", null as String?)
                addProperty("first", 10)
                addProperty("last", null as String?)
                addProperty("userID", resolvedUserId) // 這裡換成自動查出來的 ID
                addProperty("__relay_internal__pv__BarcelonaIsLoggedInrelayprovider", true)
                addProperty("__relay_internal__pv__BarcelonaHasProfileSelfReplyContextrelayprovider", true)
                addProperty("__relay_internal__pv__BarcelonaHasDearAlgoConsumptionrelayprovider", true)
                addProperty("__relay_internal__pv__BarcelonaHasEventBadgerelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaIsSearchDiscoveryEnabledrelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaHasCommunitiesrelayprovider", true)
                addProperty("__relay_internal__pv__BarcelonaHasGameScoreSharerelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaHasPublicViewCountCardrelayprovider", true)
                addProperty("__relay_internal__pv__BarcelonaHasCommunityEntityCardrelayprovider", true)
                addProperty("__relay_internal__pv__BarcelonaHasScorecardCommunityrelayprovider", true)
                addProperty("__relay_internal__pv__BarcelonaHasMusicrelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaHasNewspaperLinkStylerelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaHasMessagingrelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaHasGhostPostEmojiActivationrelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaOptionalCookiesEnabledrelayprovider", true)
                addProperty("__relay_internal__pv__BarcelonaHasDearAlgoWebProductionrelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaIsCrawlerrelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaHasCommunityTopContributorsrelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaCanSeeSponsoredContentrelayprovider", false)
                addProperty("__relay_internal__pv__BarcelonaShouldShowFediverseM075Featuresrelayprovider", true)
                addProperty("__relay_internal__pv__BarcelonaIsInternalUserrelayprovider", false)
            }

            val variablesEncoded = URLEncoder.encode(variablesJson.toString(), "UTF-8").replace("+", "%20")
            val docId = "26687434907534883"

            val rawData = "av=17841465305816972&__user=0&__a=1&__req=19&__hs=20568.HYP%3Abarcelona_web_pkg.2.1...0&dpr=1&__ccg=EXCELLENT&__rev=1038155341&__s=6xmo84%3Aspvk0k%3Adxo0m1&__hsi=7632784457274248780&__dyn=7xeUmwlEnwn8K2Wmh0no6u5U4e0yoW3q32360CEbo1nEhw2nVE4W099w8G11wBz81s8hwGwQw9m1YwBgao6C0Mo2swlo5qfK0EUjwGzE2ZwNwmE2eUlwhE2Lw6OyES1Tw8W0Lo6-3u2WE15E6O1FwCxC5E8o4J08q2K7E4u8Dxd0LCwWxW7E7C1swoo7y0sO1iwg8&__csr=gZ3ntWiFOh4QjYGtd9lvOEyveKKCOrl9FzpAh5y94Q9BGnyeemazlDppVaDyFd0CHVpEN7CCgmwCwaG2to72F9U01ukA4olxvg3meEkgnS0-K7vU6K1Swr41ewfS3F05NB94a545Z0Cw2SEcE1aAQim05YU1zu0n-ii4Vo6y6ttw3v89O442rzS6NFQbIgecEkk9TfhCEo84k8Qi2G1ho8A5-7Efbwgu7WG1DyME320CQ5Q310yaMm1eZ1eebgkk5o9U0-q0pd0g8N8w0266AAw12qm07EkrwTyS2a1KDw30Q8AKu8gswlE&__hsdp=gtFc2Co1Jho899B2Fi8A2kmT1ha462wXagVi2gphcNT5axz24o449CAf2Cw-w9EEoV-6AoU9Qskp1EIEoxgk6Ej1gowe8B0Y20xwFIad0f10Agsg5y0wA1qG8g4J0Owm2x-0Lo1360K8iwPwKwoU5a11wdt0&__hblp=08p04CglggwhAbBwBgy9gcU8kag54GxC0zU464ES3Txu7bAAxeq1QUe8y4ojxqm58aEkBxG0Rk2q78kwmU5OfwjUny98kwEx-4U5C2a0LofU5i0C84aeG369VEiwPwzyK2_x91iq1ixW5oO3K1sx22Lg&__sjsp=gtD0FC0nYd0IACkMk8yg9hrs54Egoa3z3B891B4P7pO5Oy0w&__comet_req=29&fb_dtsg=NAfux4BjKsWNwsNIXHqlAMBtWh6U20bczwjTyaid0nUp9yBHgtq7Sog%3A17864721031021537%3A1777142940&jazoest=26497&lsd=nAgYcysjmyyUzoCDgo-jpK&__spin_r=1038155341&__spin_b=trunk&__spin_t=1777146118&__crn=comet.threads.BarcelonaProfileThreadsColumnRoute&fb_api_caller_class=RelayModern&fb_api_req_friendly_name=BarcelonaProfileThreadsTabRefetchableDirectQuery&server_timestamps=true&variables=$variablesEncoded&doc_id=$docId"

            val body = rawData.toRequestBody("application/x-www-form-urlencoded".toMediaType())

            val request = Request.Builder()
                .url("https://www.threads.com/graphql/query")
                .post(body)
                .addHeader("host", "www.threads.com")
                .addHeader("content-type", "application/x-www-form-urlencoded")
                .addHeader("x-csrftoken", "DeXozfPzURpR2Dx5QoxYvwV8iOTqdj3a")
                .addHeader("x-fb-lsd", "nAgYcysjmyyUzoCDgo-jpK")
                .addHeader("cookie", "ig_did=315E69DE-E202-47F9-A63B-EF9D23DB3583; mid=aScjewALAAHG0h2y0qbwin7nqSn7; ps_l=1; ps_n=1; dpr=1.5; csrftoken=DeXozfPzURpR2Dx5QoxYvwV8iOTqdj3a; ds_user_id=65415776860; sessionid=65415776860%3As1MurMSigfPEXm%3A8%3AAYiXeN0eYdTPW7XGqy9FqUdhrbt_VDPeU9V2y65iKA")
                .addHeader("x-ig-app-id", "238260118697367")
                .addHeader("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return resultList

            var responseData = response.body?.string() ?: return resultList

            if (responseData.startsWith("for (;;);")) {
                responseData = responseData.substring(9)
            }

            val jsonObject = JsonParser.parseString(responseData).asJsonObject

            val dataElement = jsonObject.get("data")
            if (dataElement == null || dataElement.isJsonNull) {
                return resultList
            }

            var edges = dataElement.asJsonObject.getAsJsonObject("mediaData")?.getAsJsonArray("edges")
            if (edges == null) edges = dataElement.asJsonObject.getAsJsonObject("node")?.getAsJsonObject("thread_v2")?.getAsJsonArray("edges")
            if (edges == null) edges = dataElement.asJsonObject.getAsJsonObject("user")?.getAsJsonObject("thread_v2")?.getAsJsonArray("edges")
            if (edges == null) return resultList

            for (edge in edges) {
                val threadItems = edge.asJsonObject.getAsJsonObject("node")?.getAsJsonArray("thread_items") ?: continue
                for (item in threadItems) {
                    val post = item.asJsonObject.getAsJsonObject("post") ?: continue
                    val caption = post.getAsJsonObject("caption")
                    val text = caption?.get("text")?.asString ?: ""
                    val username = post.getAsJsonObject("user")?.get("username")?.asString ?: ""
                    val postId = post.get("code")?.asString ?: ""

                    // 檢查內文是否包含「任何一個」你設定的關鍵字
                    val hasMatch = keywords.any { text.contains(it, ignoreCase = true) }

                    if (hasMatch) {
                        resultList.add(PostInfo(postId, text, username))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("ThreadsCrawler", "爬取失敗", e)
        }
        return resultList
    }
}
