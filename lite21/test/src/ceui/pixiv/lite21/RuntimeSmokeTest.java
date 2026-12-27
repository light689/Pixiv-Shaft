package ceui.pixiv.lite21;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.test.InstrumentationTestCase;
import org.json.JSONObject;

public final class RuntimeSmokeTest extends InstrumentationTestCase {
    public void testStartOnApi21() throws Throwable {
        Intent intent=new Intent(getInstrumentation().getTargetContext(),MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        final Activity a=getInstrumentation().startActivitySync(intent);
        getInstrumentation().waitForIdleSync();
        assertFalse(a.isFinishing());
        assertNotNull(a.getWindow().getDecorView());
        runTestOnUiThread(new Runnable(){public void run(){a.finish();}});
    }
    public void testSecureStorageAndPkceWithoutNetwork() throws Exception {
        Vault vault=new Vault(getInstrumentation().getTargetContext());
        String value="isolated-test-only";
        vault.put("smoke",value);
        assertEquals(value,new Vault(getInstrumentation().getTargetContext()).get("smoke"));
        String raw=getInstrumentation().getTargetContext().getSharedPreferences("session_v1",0).getString("smoke","");
        assertFalse(raw.contains(value));
        vault.remove("smoke");
        PixivApi api=PixivApi.get(getInstrumentation().getTargetContext());
        Uri u=Uri.parse(api.beginLogin());
        assertEquals("https",u.getScheme());assertEquals("app-api.pixiv.net",u.getHost());
        assertEquals("S256",u.getQueryParameter("code_challenge_method"));
        assertEquals(43,u.getQueryParameter("code_challenge").length());
        try{api.finishLogin(Uri.parse("pixiv://wrong/login?code=invalid"));fail("Accepted invalid callback");}catch(java.io.IOException expected){}
        vault.remove("pkce");
    }
    public void testUpstreamModelsAndEndpointAllowlist() throws Exception {
        JSONObject work=new JSONObject("{\"id\":23,\"title\":\"Test\",\"image_urls\":{\"large\":\"https://i.pximg.net/a.jpg\"},\"meta_single_page\":{\"original_image_url\":\"https://i.pximg.net/a2.jpg\"}}");
        Artwork a=new Artwork(work);
        assertEquals(23L,a.id);assertEquals("https://i.pximg.net/a.jpg",a.display(0));
        assertEquals("https://i.pximg.net/a2.jpg",a.original(0));assertTrue(Artwork.show(work));
        work.put("x_restrict",1);assertFalse(Artwork.show(work));
        assertTrue(PixivApi.trustedImage(a.original(0)));
        assertFalse(PixivApi.trustedImage("https://i.pximg.net.evil.invalid/a.jpg"));
        try{PixivApi.validateApi("https://evil.invalid/v1/test");fail("Accepted unsafe API host");}catch(java.io.IOException expected){}
    }
    public void testPrivateShelfAndBookmarkForm() throws Exception {
        Uri url=Uri.parse(MainActivity.bookmarkUrl(123,"private","插画 & 漫画"));
        assertEquals("/v1/user/bookmarks/illust",url.getPath());
        assertEquals("123",url.getQueryParameter("user_id"));
        assertEquals("private",url.getQueryParameter("restrict"));
        assertEquals("插画 & 漫画",url.getQueryParameter("tag"));
        String[] form=DetailActivity.bookmarkForm(456,"private",java.util.Arrays.asList("收藏 A","& B"));
        assertEquals("private",form[3]);assertEquals("tags[]",form[4]);assertEquals("收藏 A",form[5]);
        assertEquals("tags[]",form[6]);assertEquals("& B",form[7]);
        try{MainActivity.bookmarkUrl(123,"invalid",null);fail("invalid privacy accepted");}catch(IllegalArgumentException expected){}
    }
    public void testAdvancedFilterMappingAndFallback() throws Exception {
        SearchOptions o=new SearchOptions();o.target="exact_match_for_tags";o.min=500;o.max=1000;o.bucket=1000;o.ai=1;o.ratio="portrait";o.resolution=2;
        o.type="illust";o.start="2026-01-01";o.excludeBookmarks=true;
        Uri uri=Uri.parse(o.url("初音ミク"));assertEquals("初音ミク 1000users入り",uri.getQueryParameter("word"));assertEquals("500",uri.getQueryParameter("bookmark_num_min"));
        assertEquals("1",uri.getQueryParameter("search_ai_type"));assertEquals("1000",uri.getQueryParameter("height_min"));assertEquals("2999",uri.getQueryParameter("width_max"));assertEquals("exact_match_for_tags",uri.getQueryParameter("search_target"));
        JSONObject j=new JSONObject().put("id",5).put("type","illust").put("width",1200).put("height",1800).put("total_bookmarks",900).put("illust_ai_type",1);
        assertTrue(o.accepts(j));j.put("is_bookmarked",true);assertFalse(o.accepts(j));j.put("is_bookmarked",false).put("illust_ai_type",2);assertFalse(o.accepts(j));j.put("illust_ai_type",1).put("total_bookmarks",1001);assertFalse(o.accepts(j));
        assertTrue(SearchOptions.dateValid("2024-02-29"));assertFalse(SearchOptions.dateValid("2025-02-29"));
    }
    public void testV3DetailAndFilterSheetStart() throws Throwable {
        Intent detail=new Intent(getInstrumentation().getTargetContext(),DetailActivity.class);detail.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);detail.putExtra("private_shelf",true);
        final Activity a=getInstrumentation().startActivitySync(detail);getInstrumentation().waitForIdleSync();
        assertFalse(a.isFinishing());assertTrue((a.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0);
        assertTrue(a.getWindow().getDecorView().findViewById(android.R.id.content) instanceof android.widget.FrameLayout);
        runTestOnUiThread(new Runnable(){public void run(){
            FilterSheet.show(a,new SearchOptions(),new FilterSheet.Apply(){public void apply(SearchOptions o){}});
        }});getInstrumentation().waitForIdleSync();
        runTestOnUiThread(new Runnable(){public void run(){a.finish();}});
    }
    public void testAgeRatingUsesOnlyOfficialClassification() throws Exception {
        JSONObject work=new JSONObject().put("id",42).put("visible",true).put("type","illust");
        SearchOptions o=new SearchOptions();
        assertEquals(AgeRating.SAFE_ONLY,o.age);
        assertTrue(o.accepts(work)); // absent metadata follows upstream default
        work.put("x_restrict",0).put("sanity_level",6);
        assertTrue(o.accepts(work)); // sanity_level is not Pixiv age classification
        work.put("x_restrict",1).put("sanity_level",0);
        assertFalse(o.accepts(work));assertTrue(Artwork.show(work,AgeRating.R18));
        assertFalse(Artwork.show(work,AgeRating.R18G));assertTrue(Artwork.show(work,AgeRating.RESTRICTED));
        o.age=AgeRating.R18;assertTrue(o.accepts(work));assertEquals(1,o.count());
        work.put("x_restrict",2);
        assertFalse(o.accepts(work));assertTrue(Artwork.show(work,AgeRating.R18G));assertTrue(Artwork.show(work,AgeRating.RESTRICTED));assertTrue(Artwork.show(work,AgeRating.ALL));
        work.put("visible",false);assertFalse(Artwork.show(work,AgeRating.ALL));
        work.put("visible",true).put("x_restrict",3);assertFalse(Artwork.show(work,AgeRating.ALL));
        work.put("x_restrict","unknown");assertFalse(Artwork.show(work,AgeRating.ALL));
        assertEquals(AgeRating.SAFE_ONLY,AgeRating.parse("INVALID"));
        assertEquals(AgeRating.R18G,AgeRating.parse("R18G"));
        // The query may carry search filters, never a spoofed age or account setting.
        Uri search=Uri.parse(o.url("test"));
        assertNull(search.getQueryParameter("x_restrict"));assertNull(search.getQueryParameter("restrict"));
    }
}
