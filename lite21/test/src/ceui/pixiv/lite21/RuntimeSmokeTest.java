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
}
