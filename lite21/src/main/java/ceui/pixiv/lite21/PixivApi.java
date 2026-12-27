package ceui.pixiv.lite21;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Minimal API 21 transport, implementing the upstream Pixiv OAuth/REST contract.
 * No upstream telemetry, premium-session borrowing, proxy or insecure TLS override. */
final class PixivApi {
    static final String API = "https://app-api.pixiv.net/";
    static final String OAUTH = "https://oauth.secure.pixiv.net/auth/token";
    static final String REDIRECT = API+"web/v1/users/auth/pixiv/callback";
    private final Vault vault;
    private JSONObject session;
    private static PixivApi singleton;
    static synchronized PixivApi get(Context c) {
        if (singleton == null) singleton = new PixivApi(c);
        return singleton;
    }
    private PixivApi(Context c) {
        vault = new Vault(c);
        try { String s=vault.get("session"); if(s!=null) session=new JSONObject(s); }
        catch(Exception e) { vault.remove("session"); }
    }
    synchronized boolean loggedIn() {return session!=null && !session.optString("refresh_token").isEmpty();}
    synchronized long userId() {JSONObject u=session==null?null:session.optJSONObject("user"); return u==null?0:u.optLong("id");}
    synchronized String userName() {JSONObject u=session==null?null:session.optJSONObject("user");return u==null?"Pixiv":u.optString("name","Pixiv");}
    synchronized void logout() { session=null;vault.remove("session");vault.remove("pkce"); }
    static String b64(byte[] bytes) { return Base64.encodeToString(bytes,Base64.NO_WRAP|Base64.URL_SAFE|Base64.NO_PADDING); }
    synchronized String beginLogin() throws Exception {
        byte[] random=new byte[32]; new SecureRandom().nextBytes(random);
        String verifier=b64(random);
        String challenge=b64(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes("US-ASCII")));
        JSONObject state=new JSONObject().put("verifier",verifier).put("expires",System.currentTimeMillis()+10*60*1000);
        vault.put("pkce",state.toString());
        return Uri.parse(API+"web/v1/login").buildUpon()
            .appendQueryParameter("code_challenge",challenge)
            .appendQueryParameter("code_challenge_method","S256")
            .appendQueryParameter("client","pixiv-android").build().toString();
    }
    synchronized void finishLogin(Uri uri) throws Exception {
        if(uri==null || !"pixiv".equals(uri.getScheme()) || !"account".equals(uri.getHost()) ||
                !"/login".equals(uri.getPath())) throw new IOException("无效登录回调");
        String code=uri.getQueryParameter("code"), raw=vault.get("pkce");
        if(code==null || code.isEmpty() || raw==null) throw new IOException("请重新发起登录");
        JSONObject pending=new JSONObject(raw);
        if(pending.optLong("expires")<System.currentTimeMillis()) {vault.remove("pkce");throw new IOException("登录已超时，请重新登录");}
        vault.remove("pkce"); // one use, even on error; retry via a fresh PKCE flow
        saveToken(token("authorization_code","code",code,"code_verifier",pending.getString("verifier"),"redirect_uri",REDIRECT));
    }
    /** Refresh-token import is local only. No password or token is sent anywhere except Pixiv OAuth. */
    synchronized void importRefresh(String ownRefreshToken) throws Exception {
        if(ownRefreshToken==null || ownRefreshToken.trim().isEmpty()) throw new IOException("请输入你自己的刷新令牌");
        saveToken(token("refresh_token","refresh_token",ownRefreshToken.trim()));
    }
    private JSONObject token(String grant,String... params) throws Exception {
        ArrayList<String> pairs=new ArrayList<>(Arrays.asList("client_id",PublicClientConfig.CLIENT_ID,
            "client_secret",PublicClientConfig.CLIENT_SECRET,"grant_type",grant,"include_policy","true","get_secure_url","true"));
        Collections.addAll(pairs,params);
        return request(OAUTH,null,form(pairs.toArray(new String[0])), true);
    }
    private void saveToken(JSONObject raw) throws Exception {
        JSONObject nested=raw.optJSONObject("response"); if(nested!=null && !raw.has("access_token")) raw=nested;
        String access=raw.optString("access_token"), refresh=raw.optString("refresh_token");
        if(access.isEmpty() || refresh.isEmpty()) throw new IOException("Pixiv 未返回有效会话");
        JSONObject u=raw.optJSONObject("user");
        if(u==null && session!=null) u=session.optJSONObject("user");
        JSONObject next=new JSONObject().put("access_token",access).put("refresh_token",refresh)
             .put("expires_at",System.currentTimeMillis()+Math.max(60,raw.optLong("expires_in",3600))*1000L);
        if(u!=null) next.put("user",new JSONObject().put("id",u.optLong("id")).put("name",u.optString("name")));
        vault.put("session",next.toString());
        session=next;
    }
    private synchronized String access(boolean force) throws Exception {
        if(!loggedIn()) throw new IOException("请先登录 Pixiv");
        if(force || session.optLong("expires_at") < System.currentTimeMillis()+60000)
            saveToken(token("refresh_token","refresh_token",session.getString("refresh_token")));
        return session.getString("access_token");
    }
    JSONObject getJson(String url) throws Exception {
        validateApi(url);
        String bearer=access(false);
        try { return request(url,bearer,null,false); }
        catch(HttpError e){if(e.status!=401) throw e;return request(url,access(true),null,false);}
    }
    JSONObject post(String path,String... pairs) throws Exception {
        String url=API+path;validateApi(url);
        try{return request(url,access(false),form(pairs),false);}
        catch(HttpError e){if(e.status!=401)throw e;return request(url,access(true),form(pairs),false);}
    }
    static String url(String path,String... params) {
        Uri.Builder b=Uri.parse(API+path).buildUpon();
        for(int i=0;i<params.length;i+=2)b.appendQueryParameter(params[i],params[i+1]);
        return b.build().toString();
    }
    static boolean trustedImage(String text) {
        try { URL u=new URL(text);return "https".equals(u.getProtocol()) && u.getUserInfo()==null &&
            (u.getPort()==-1||u.getPort()==443)&& "i.pximg.net".equalsIgnoreCase(u.getHost()); }
        catch(Exception e){return false;}
    }
    static void validateApi(String text) throws Exception {
        URL u=new URL(text);
        if(!"https".equals(u.getProtocol())||!"app-api.pixiv.net".equalsIgnoreCase(u.getHost())||
           u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||
           !(u.getPath().startsWith("/v1/")||u.getPath().startsWith("/v2/")))
            throw new IOException("不安全的 API 地址");
    }
    static HttpsURLConnection imageConnection(String text) throws Exception {
        if(!trustedImage(text))throw new IOException("不受信任的图片地址");
        HttpsURLConnection c=open(text);
        c.setRequestProperty("Referer",API);
        c.setRequestProperty("User-Agent","PixShaft-Lite/0.1 Android/"+Build.VERSION.RELEASE);
        return c;
    }
    private static HttpsURLConnection open(String url) throws Exception {
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);
        c.setUseCaches(false);
        return c;
    }
    private static JSONObject request(String text,String token,String body,boolean oauth) throws Exception {
        if(oauth){if(!OAUTH.equals(text))throw new IOException("无效 OAuth 地址");}else validateApi(text);
        HttpsURLConnection c=open(text);
        try {
            SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'+00:00'",Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            String time=f.format(new Date());
            String hash=hex(MessageDigest.getInstance("MD5").digest((time+PublicClientConfig.HEADER_SALT).getBytes("UTF-8")));
            c.setRequestProperty("User-Agent","PixivAndroidApp/5.0.234 (Android "+Build.VERSION.RELEASE+"; "+Build.MODEL+")");
            c.setRequestProperty("App-OS","android");
            c.setRequestProperty("App-OS-Version",Build.VERSION.RELEASE);
            c.setRequestProperty("App-Version","5.0.234");
            c.setRequestProperty("Accept-Language",Locale.getDefault().toString().replace('_','-'));
            c.setRequestProperty("X-Client-Time",time);c.setRequestProperty("X-Client-Hash",hash);
            if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
            if(body!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=utf-8");
                byte[] bytes=body.getBytes("UTF-8");c.setFixedLengthStreamingMode(bytes.length);
                OutputStream out=c.getOutputStream();try{out.write(bytes);}finally{out.close();}
            }
            int status=c.getResponseCode();
            if(status<200||status>=300)throw new HttpError(status); // never display a token/body
            byte[] data=read(c.getInputStream(),4*1024*1024);
            if(data.length==0)return new JSONObject();
            return new JSONObject(new String(data,"UTF-8"));
        }finally{c.disconnect();}
    }
    static byte[] read(InputStream in,int max) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] chunk=new byte[8192];int n,total=0;
        try{while((n=in.read(chunk))!=-1){if((total+=n)>max)throw new IOException("响应过大");out.write(chunk,0,n);}return out.toByteArray();}
        finally{in.close();}
    }
    static String form(String... p)throws Exception{
        StringBuilder b=new StringBuilder();for(int i=0;i<p.length;i+=2){
            if(i>0)b.append('&');b.append(URLEncoder.encode(p[i],"UTF-8")).append('=').append(URLEncoder.encode(p[i+1],"UTF-8"));}
        return b.toString();
    }
    private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.US,"%02x",v&255));return s.toString();}
    static final class HttpError extends IOException {
        final int status;HttpError(int s){super("Pixiv 返回 HTTP "+s);status=s;}
    }
}
