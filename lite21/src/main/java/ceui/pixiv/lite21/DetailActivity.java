package ceui.pixiv.lite21;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.Gravity;
import android.widget.*;
import android.text.Html;
import org.json.JSONObject;
import java.net.URL;
import java.io.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

public class DetailActivity extends Activity {
    private static final int SAVE=81;
    private final ExecutorService jobs=Executors.newSingleThreadExecutor();
    private PixivApi api;private Images images;private Artwork art;
    private int page;private ImageView image;
    private TextView name,artist,count,caption,tags,status;
    private Button back,next,bookmark,save;
    private String pendingDownload;
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);api=PixivApi.get(this);images=new Images();
        if(b!=null){page=b.getInt("page",0);pendingDownload=b.getString("pending");}
        LinearLayout root=Ui.column(this);root.setBackgroundColor(Ui.PAPER);root.setFitsSystemWindows(true);
        LinearLayout toolbar=Ui.row(this);toolbar.setBackgroundColor(Ui.WHITE);
        Button close=Ui.button(this,"返回");close.setOnClickListener(new View.OnClickListener(){public void onClick(View v){finish();}});toolbar.addView(close);
        name=Ui.text(this,"作品",18,Ui.INK,true);name.setGravity(Gravity.CENTER_VERTICAL);toolbar.addView(name,new LinearLayout.LayoutParams(0,-1,1));root.addView(toolbar);
        ScrollView scroll=new ScrollView(this);LinearLayout content=Ui.column(this);Ui.pad(content,12);scroll.addView(content);
        artist=Ui.text(this,"",15,Ui.MUTED,false);content.addView(artist);
        image=new ImageView(this);image.setBackgroundColor(0xFFE3EDF1);image.setScaleType(ImageView.ScaleType.FIT_CENTER);content.addView(image,new LinearLayout.LayoutParams(-1,Ui.dp(this,410)));
        LinearLayout pages=Ui.row(this);back=Ui.button(this,"上一张");next=Ui.button(this,"下一张");
        count=Ui.text(this,"",14,Ui.INK,false);count.setGravity(Gravity.CENTER);
        pages.addView(back,new LinearLayout.LayoutParams(0,-2,1));pages.addView(count,new LinearLayout.LayoutParams(0,-1,1));pages.addView(next,new LinearLayout.LayoutParams(0,-2,1));content.addView(pages);
        back.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(art!=null&&page>0){page--;showPage();}}});
        next.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(art!=null&&page+1<art.pages.size()){page++;showPage();}}});
        LinearLayout actions=Ui.row(this);bookmark=Ui.button(this,"收藏");save=Ui.button(this,"保存原图");
        actions.addView(bookmark,new LinearLayout.LayoutParams(0,-2,1));actions.addView(save,new LinearLayout.LayoutParams(0,-2,1));content.addView(actions);
        bookmark.setEnabled(false);save.setEnabled(false);
        bookmark.setOnClickListener(new View.OnClickListener(){public void onClick(View v){toggleBookmark();}});
        save.setOnClickListener(new View.OnClickListener(){public void onClick(View v){copyOriginal();}});
        Button external=Ui.button(this,"在 Pixiv 网页查看");content.addView(external);
        final long id=getIntent().getLongExtra("id",0);
        external.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(id>0)try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.pixiv.net/artworks/"+id)));}catch(Exception e){Ui.error(DetailActivity.this,"没有可用浏览器");}}});
        caption=Ui.text(this,"",15,Ui.INK,false);Ui.pad(caption,8);content.addView(caption);
        tags=Ui.text(this,"",13,Ui.BLUE,false);Ui.pad(tags,8);content.addView(tags);
        status=Ui.text(this,"正在读取作品…",13,Ui.MUTED,false);Ui.pad(status,8);content.addView(status);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        if(id<=0){status.setText("作品编号无效");return;}
        jobs.execute(new Runnable(){public void run(){
            try{JSONObject j=api.getJson(PixivApi.url("v1/illust/detail","filter","for_android","illust_id",String.valueOf(id))).getJSONObject("illust");
                if(!Artwork.show(j))throw new IOException("此作品不属于 Lite 默认显示的普通内容");
                final Artwork result=new Artwork(j);runOnUiThread(new Runnable(){public void run(){
                if(isFinishing()||isDestroyed())return;art=result;page=Math.max(0,Math.min(page,art.pages.size()-1));name.setText(art.title);artist.setText(art.artist);
                caption.setText(Html.fromHtml(art.caption));StringBuilder t=new StringBuilder();for(ceui.lisa.models.TagsBean x:art.tags){if(t.length()>0)t.append("  ");t.append('#').append(x.getName());}
                tags.setText(t);bookmark.setEnabled(true);save.setEnabled(true);status.setText("静态预览 · "+art.type);showPage();
                }});
            }catch(Exception e){final String msg=Ui.safeError(e);runOnUiThread(new Runnable(){public void run(){if(!isFinishing()&&!isDestroyed())status.setText(msg);}});}
        }});
    }
    private void showPage(){if(art==null)return;count.setText((page+1)+" / "+art.pages.size());back.setEnabled(page>0);next.setEnabled(page+1<art.pages.size());
        bookmark.setText(art.bookmarked?"取消收藏":"收藏");images.load(art.display(page),image,Math.min(1440,Math.max(800,Ui.dp(this,410))));save.setEnabled(PixivApi.trustedImage(art.original(page)));}
    private void toggleBookmark(){if(art==null)return;final boolean add=!art.bookmarked;bookmark.setEnabled(false);
        jobs.execute(new Runnable(){public void run(){String error=null;try{
            if(add)api.post("v2/illust/bookmark/add","illust_id",String.valueOf(art.id),"restrict","public");
            else api.post("v1/illust/bookmark/delete","illust_id",String.valueOf(art.id));
        }catch(Exception e){error=Ui.safeError(e);}
        final String problem=error;runOnUiThread(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;bookmark.setEnabled(true);if(problem==null){art.bookmarked=add;bookmark.setText(add?"取消收藏":"收藏");}else Ui.error(DetailActivity.this,problem);}});}});
    }
    private void copyOriginal(){if(art==null)return;String url=art.original(page);if(!PixivApi.trustedImage(url)){Ui.error(this,"没有安全的图片地址");return;}
        pendingDownload=url;String ext=".jpg";String mime="image/jpeg";
        try{String path=new URL(url).getPath().toLowerCase(java.util.Locale.US);if(path.endsWith(".png")){ext=".png";mime="image/png";}else if(path.endsWith(".webp")){ext=".webp";mime="image/webp";}}catch(Exception ignored){}
        Intent picker=new Intent(Intent.ACTION_CREATE_DOCUMENT);picker.addCategory(Intent.CATEGORY_OPENABLE);picker.setType(mime);picker.putExtra(Intent.EXTRA_TITLE,art.id+"_p"+page+ext);
        try{startActivityForResult(picker,SAVE);}catch(Exception e){pendingDownload=null;Ui.error(this,"没有可用的系统文件选择器");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=SAVE)return;
        final String url=pendingDownload;pendingDownload=null;if(result!=RESULT_OK||data==null||data.getData()==null||url==null)return;
        final Uri destination=data.getData();save.setEnabled(false);status.setText("正在保存图片…");
        jobs.execute(new Runnable(){public void run(){String error=null;
            try{HttpsURLConnection c=PixivApi.imageConnection(url);
                try{if(c.getResponseCode()!=200)throw new IOException("图片下载失败");
                    InputStream in=c.getInputStream();OutputStream out=getContentResolver().openOutputStream(destination,"w");
                    try{if(out==null)throw new IOException("无法写入目标文件");byte[] buf=new byte[16384];long total=0;int n;
                        while((n=in.read(buf))!=-1){if((total+=n)>60L*1024*1024)throw new IOException("图片超过 60 MB");if(Thread.currentThread().isInterrupted())throw new IOException("保存中断");out.write(buf,0,n);}
                        out.flush();
                    }finally{try{in.close();}finally{if(out!=null)out.close();}}
                }finally{c.disconnect();}
            }catch(Exception e){error=Ui.safeError(e);}
            final String problem=error;runOnUiThread(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;
                save.setEnabled(true);status.setText(problem==null?"图片已保存":problem+"（目标可能保留部分文件）");
            }});
        }});
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putInt("page",page);out.putString("pending",pendingDownload);super.onSaveInstanceState(out);}
    @Override protected void onDestroy(){images.close();jobs.shutdownNow();super.onDestroy();}
}
