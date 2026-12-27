package ceui.pixiv.lite21;

import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

/** Bounded request concurrency and memory. Preview images are decoded at the display size. */
final class Images {
    private final LruCache<String,Bitmap> cache;
    private final ExecutorService worker=Executors.newFixedThreadPool(2);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private volatile boolean closed;
    Images(){
        int budget=(int)Math.max(2*1024*1024,Math.min(8*1024*1024,Runtime.getRuntime().maxMemory()/12));
        cache=new LruCache<String,Bitmap>(budget){@Override protected int sizeOf(String k,Bitmap v){return v.getByteCount();}};
    }
    void load(final String url,final ImageView view,final int target){
        final String key=url+"|"+target;view.setTag(key);view.setImageDrawable(null);
        Bitmap hit=cache.get(key);if(hit!=null){view.setImageBitmap(hit);return;}
        if(closed||!PixivApi.trustedImage(url))return;
        worker.execute(new Runnable(){public void run(){
            if(closed||Thread.currentThread().isInterrupted())return;
            try {
                HttpsURLConnection c=PixivApi.imageConnection(url);byte[] bytes;
                try{
                    if(c.getResponseCode()!=200)return;
                    bytes=PixivApi.read(c.getInputStream(),12*1024*1024);
                }finally{c.disconnect();}
                BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
                if(o.outWidth<=0||o.outHeight<=0)return;
                int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>target*2 && sample<256)sample*=2;
                o.inJustDecodeBounds=false;o.inSampleSize=sample;o.inPreferredConfig=Bitmap.Config.RGB_565;
                final Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
                if(bmp==null||closed)return;cache.put(key,bmp);
                handler.post(new Runnable(){public void run(){if(!closed&&key.equals(view.getTag()))view.setImageBitmap(bmp);}});
            }catch(Exception ignored){ /* no credential or URL in logs; preview stays empty */ }
        }});
    }
    void close(){closed=true;worker.shutdownNow();cache.evictAll();handler.removeCallbacksAndMessages(null);}
}
