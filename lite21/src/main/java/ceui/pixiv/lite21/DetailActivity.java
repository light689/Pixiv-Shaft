package ceui.pixiv.lite21;

import android.app.Activity;
import android.content.Intent;
import android.content.DialogInterface;
import android.view.ViewTreeObserver;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.app.AlertDialog;
import org.json.JSONArray;
import java.util.ArrayList;
import java.util.List;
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
    private TextView name,artist,count,caption,tags,status,topTitle;
    private FrameLayout stage;private LinearLayout actionBar,topBar;private ScrollView scroll;
    private String bookmarkRestrict;private final ArrayList<String> bookmarkTags=new ArrayList<>();private boolean bookmarkKnown;
    private Button back,next,bookmark,save;
    private String pendingDownload;
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);api=PixivApi.get(this);images=new Images();
        if(b!=null){page=b.getInt("page",0);pendingDownload=b.getString("pending");}
        if(getIntent().getBooleanExtra("private_shelf",false))getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(0xFF262331);getWindow().setNavigationBarColor(0xFF262331);
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Ui.PAPER);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setPadding(0,0,0,Ui.dp(DetailActivity.this,88));
        LinearLayout content=Ui.column(this);scroll.addView(content,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        // API21 V3 content recipe: image-first edge-to-edge stage, with overlay chrome.
        stage=new FrameLayout(this);stage.setBackgroundColor(0xFF262331);
        image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setAdjustViewBounds(true);image.setMinimumHeight(Ui.dp(DetailActivity.this,340));
        stage.addView(image,new FrameLayout.LayoutParams(-1,-2));content.addView(stage,new LinearLayout.LayoutParams(-1,-2));
        count=Ui.text(this,"",13,0xFFFFFFFF,true);count.setGravity(Gravity.CENTER);count.setBackground(Ui.rounded(this,0xD92B2935,22));count.setPadding(Ui.dp(DetailActivity.this,14),0,Ui.dp(DetailActivity.this,14),0);
        FrameLayout.LayoutParams countLp=new FrameLayout.LayoutParams(-2,Ui.dp(DetailActivity.this,48),Gravity.BOTTOM|Gravity.END);countLp.setMargins(0,0,Ui.dp(DetailActivity.this,12),Ui.dp(DetailActivity.this,12));stage.addView(count,countLp);
        count.setVisibility(View.GONE);
        image.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(art!=null)openViewer();}});
        LinearLayout pages=Ui.row(this);Ui.pad(pages,8);back=Ui.button(this,"上一张");next=Ui.button(this,"下一张");
        pages.addView(back,new LinearLayout.LayoutParams(0,-2,1));pages.addView(next,new LinearLayout.LayoutParams(0,-2,1));content.addView(pages);
        back.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(art!=null&&page>0){page--;showPage();}}});
        next.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(art!=null&&page+1<art.pages.size()){page++;showPage();}}});
        LinearLayout info=Ui.column(this);Ui.pad(info,18);content.addView(info);
        name=Ui.text(this,"作品",26,Ui.INK,true);name.setTextIsSelectable(true);info.addView(name);
        artist=Ui.text(this,"",15,Ui.MUTED,false);info.addView(artist);
        caption=Ui.text(this,"",15,Ui.INK,false);caption.setTextIsSelectable(true);caption.setPadding(0,Ui.dp(DetailActivity.this,16),0,Ui.dp(DetailActivity.this,12));info.addView(caption);
        tags=Ui.text(this,"",14,Ui.BLUE,false);tags.setTextIsSelectable(true);info.addView(tags);
        status=Ui.text(this,"正在读取作品…",13,Ui.MUTED,false);Ui.pad(status,8);info.addView(status);
        final long id=getIntent().getLongExtra("id",0);
        topBar=Ui.row(this);Ui.pad(topBar,10);topBar.setGravity(Gravity.CENTER_VERTICAL);
        Button close=Ui.glass(this,"‹");close.setContentDescription("返回");close.setOnClickListener(new View.OnClickListener(){public void onClick(View v){finish();}});topBar.addView(close,new LinearLayout.LayoutParams(Ui.dp(DetailActivity.this,48),Ui.dp(DetailActivity.this,48)));
        topTitle=Ui.text(this,"",17,Ui.INK,true);topTitle.setGravity(Gravity.CENTER);topTitle.setSingleLine();topTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);topBar.addView(topTitle,new LinearLayout.LayoutParams(0,Ui.dp(DetailActivity.this,48),1));topTitle.setAlpha(0);
        Button menu=Ui.glass(this,"⋯");menu.setContentDescription("更多");topBar.addView(menu,new LinearLayout.LayoutParams(Ui.dp(DetailActivity.this,48),Ui.dp(DetailActivity.this,48)));
        menu.setOnClickListener(new View.OnClickListener(){public void onClick(View v){new AlertDialog.Builder(DetailActivity.this).setTitle("作品操作").setItems(new String[]{"在 Pixiv 网页查看","大图浏览","收藏夹设置"},new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int i){if(i==0&&id>0)try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.pixiv.net/artworks/"+id)));}catch(Exception e){Ui.error(DetailActivity.this,"没有可用浏览器");}if(i==1&&art!=null)openViewer();if(i==2&&art!=null)bookmarkDialog();}}).show();}});
        root.addView(topBar,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        scroll.getViewTreeObserver().addOnScrollChangedListener(new ViewTreeObserver.OnScrollChangedListener(){public void onScrollChanged(){float f=Math.min(1f,scroll.getScrollY()/(float)Ui.dp(DetailActivity.this,64));topBar.setBackgroundColor(((int)(f*235)<<24)|(Ui.PAPER&0xffffff));topTitle.setAlpha(f);}});
        actionBar=Ui.row(this);actionBar.setPadding(Ui.dp(DetailActivity.this,5),Ui.dp(DetailActivity.this,4),Ui.dp(DetailActivity.this,5),Ui.dp(DetailActivity.this,4));actionBar.setBackground(Ui.rounded(this,0xE6262331,28));actionBar.setElevation(Ui.dp(DetailActivity.this,6));
        bookmark=Ui.glass(this,"♡ 收藏");save=Ui.glass(this,"↓ 保存原图");actionBar.addView(save);actionBar.addView(bookmark);
        bookmark.setEnabled(false);save.setEnabled(false);bookmark.setOnClickListener(new View.OnClickListener(){public void onClick(View v){bookmarkDialog();}});save.setOnClickListener(new View.OnClickListener(){public void onClick(View v){copyOriginal();}});
        FrameLayout.LayoutParams fab=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);fab.bottomMargin=Ui.dp(DetailActivity.this,20);root.addView(actionBar,fab);
        setContentView(root);
        if(id<=0){status.setText("作品编号无效");return;}
        jobs.execute(new Runnable(){public void run(){
            try{JSONObject j=api.getJson(PixivApi.url("v1/illust/detail","filter","for_android","illust_id",String.valueOf(id))).getJSONObject("illust");
                if(!Artwork.show(j,AgeRating.parse(getIntent().getStringExtra("age_rating"))))throw new IOException("此作品不符合当前年龄分级或账号访问范围");
                final Artwork result=new Artwork(j);
                String r=null;boolean known=false;ArrayList<String> savedTags=new ArrayList<>();
                try{JSONObject detail=api.getJson(PixivApi.url("v2/illust/bookmark/detail","illust_id",""+id)).getJSONObject("bookmark_detail");
                    result.bookmarked=detail.optBoolean("is_bookmarked");r=detail.optString("restrict");known=detail.has("is_bookmarked")&&(!result.bookmarked||"public".equals(r)||"private".equals(r));
                    JSONArray ts=detail.optJSONArray("tags");if(ts!=null)for(int n=0;n<ts.length();n++){JSONObject t=ts.optJSONObject(n);if(t!=null&&t.optBoolean("is_registered"))savedTags.add(t.optString("name"));}
                }catch(Exception ignored){ /* existing collection metadata unavailable: do not overwrite it */ }
                final String visibility=r;final boolean verified=known;final ArrayList<String> registered=savedTags;
                runOnUiThread(new Runnable(){public void run(){
                if(isFinishing()||isDestroyed())return;art=result;bookmarkRestrict=visibility;bookmarkKnown=verified;bookmarkTags.clear();bookmarkTags.addAll(registered);if("private".equals(bookmarkRestrict)&&art.bookmarked)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);page=Math.max(0,Math.min(page,art.pages.size()-1));name.setText(art.title);topTitle.setText(art.title);artist.setText(art.artist+" · "+AgeRating.classificationLabel(art.ageCode));
                caption.setText(Html.fromHtml(art.caption));StringBuilder t=new StringBuilder();for(ceui.lisa.models.TagsBean x:art.tags){if(t.length()>0)t.append("  ");t.append('#').append(x.getName());}
                tags.setText(t);bookmark.setEnabled(true);save.setEnabled(true);status.setText("静态预览 · "+art.type);showPage();
                }});
            }catch(Exception e){final String msg=Ui.safeError(e);runOnUiThread(new Runnable(){public void run(){if(!isFinishing()&&!isDestroyed())status.setText(msg);}});}
        }});
    }
    private void showPage(){if(art==null)return;count.setText((page+1)+" / "+art.pages.size());count.setVisibility(art.pages.size()>1?View.VISIBLE:View.GONE);back.setVisibility(art.pages.size()>1?View.VISIBLE:View.GONE);next.setVisibility(art.pages.size()>1?View.VISIBLE:View.GONE);back.setEnabled(page>0);next.setEnabled(page+1<art.pages.size());
        updateBookmark();images.load(art.display(page),image,Math.min(1440,Math.max(800,getResources().getDisplayMetrics().widthPixels)));save.setEnabled(PixivApi.trustedImage(art.original(page)));}
    private void updateBookmark(){bookmark.setText(!art.bookmarked?"♡ 收藏":("private".equals(bookmarkRestrict)?"♥ 私人":"♥ 已收藏"));}
    /** Existing tags and restriction are loaded from the real bookmark-detail endpoint; never
     * overwrite them when the read failed. For new works, privacy is an explicit selection. */
    private void bookmarkDialog(){
        if(art==null)return;
        if(art.bookmarked&&!bookmarkKnown){Ui.error(this,"尚未读取现有收藏信息，请重新打开作品后再编辑。");return;}
        final LinearLayout form=Ui.column(this);Ui.pad(form,16);
        RadioGroup choices=new RadioGroup(this);choices.setOrientation(RadioGroup.VERTICAL);
        RadioButton pub=new RadioButton(this);pub.setId(101);pub.setText("公开收藏");
        RadioButton priv=new RadioButton(this);priv.setId(102);priv.setText("私人收藏");
        choices.addView(pub);choices.addView(priv);choices.check("private".equals(bookmarkRestrict)||getIntent().getBooleanExtra("private_shelf",false)?102:101);
        form.addView(choices);
        final EditText tagInput=new EditText(this);tagInput.setHint("收藏夹标签（每行一个，可留空）");tagInput.setMinLines(2);tagInput.setMaxLines(6);StringBuilder old=new StringBuilder();for(String tag:bookmarkTags){if(old.length()>0)old.append('\n');old.append(tag);}tagInput.setText(old);form.addView(tagInput);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle("收藏夹").setView(form).setNegativeButton("取消",null)
          .setPositiveButton("保存",new DialogInterface.OnClickListener(){public void onClick(DialogInterface dlg,int i){String visibility=choices.getCheckedRadioButtonId()==102?"private":"public";ArrayList<String> entered=new ArrayList<>();for(String raw:tagInput.getText().toString().split("\n")){String t=raw.trim();if(!t.isEmpty()&&!entered.contains(t))entered.add(t);}changeBookmark(visibility,entered,false);}});
        if(art.bookmarked)b.setNeutralButton("取消收藏",new DialogInterface.OnClickListener(){public void onClick(DialogInterface dlg,int i){new AlertDialog.Builder(DetailActivity.this).setTitle("取消此作品的收藏？").setNegativeButton("返回",null).setPositiveButton("取消收藏",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int y){changeBookmark(null,new ArrayList<String>(),true);}}).show();}});
        AlertDialog dialog=b.create();if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
    }
    static String[] bookmarkForm(long id,String restrict,List<String> tags){
        if(!"private".equals(restrict)&&!"public".equals(restrict))throw new IllegalArgumentException("restrict");
        ArrayList<String> args=new ArrayList<>();args.add("illust_id");args.add(""+id);args.add("restrict");args.add(restrict);
        for(String tag:tags){args.add("tags[]");args.add(tag);}return args.toArray(new String[0]);
    }
    private void changeBookmark(final String visibility,final ArrayList<String> tagValues,boolean remove){
        if(art==null)return;bookmark.setEnabled(false);final long id=art.id;
        jobs.execute(new Runnable(){public void run(){String error=null;try{
             if(remove)api.post("v1/illust/bookmark/delete","illust_id",""+id);
             else api.post("v2/illust/bookmark/add",bookmarkForm(id,visibility,tagValues));
        }catch(Exception e){error=Ui.safeError(e);}final String problem=error;
        runOnUiThread(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;bookmark.setEnabled(true);
            if(problem!=null){Ui.error(DetailActivity.this,problem);return;}
            art.bookmarked=!remove;bookmarkKnown=true;bookmarkRestrict=visibility;bookmarkTags.clear();bookmarkTags.addAll(tagValues);if("private".equals(visibility))getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);updateBookmark();setResult(RESULT_OK);
        }});}});
    }
    /** Immersive secondary viewer: actual page bitmap, pinch zoom and horizontal swipe.
     * Pixel effects requiring recent Android APIs are intentionally not enabled here. */
    private void openViewer(){
        final android.app.Dialog d=new android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        FrameLayout v=new FrameLayout(this);v.setBackgroundColor(0xFF141318);
        ImageView large=new ImageView(this);large.setScaleType(ImageView.ScaleType.FIT_CENTER);v.addView(large,new FrameLayout.LayoutParams(-1,-1));
        TextView indicator=Ui.text(this,"",14,0xFFFFFFFF,true);indicator.setGravity(Gravity.CENTER);indicator.setBackground(Ui.rounded(this,0xD92B2935,24));
        FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(Ui.dp(DetailActivity.this,105),Ui.dp(DetailActivity.this,48),Gravity.TOP|Gravity.END);ip.setMargins(0,Ui.dp(DetailActivity.this,12),Ui.dp(DetailActivity.this,12),0);v.addView(indicator,ip);
        Button close=Ui.glass(this,"‹ 返回");FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,Ui.dp(DetailActivity.this,48),Gravity.TOP|Gravity.START);cp.setMargins(Ui.dp(DetailActivity.this,12),Ui.dp(DetailActivity.this,12),0,0);v.addView(close,cp);close.setOnClickListener(new View.OnClickListener(){public void onClick(View w){d.dismiss();}});
        final Runnable refresh=new Runnable(){public void run(){large.setScaleX(1);large.setScaleY(1);large.setTranslationX(0);large.setTranslationY(0);images.load(art.display(page),large,Math.min(1600,Math.max(900,getResources().getDisplayMetrics().widthPixels)));indicator.setText((page+1)+" / "+art.pages.size());}};
        ScaleGestureDetector zoom=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){public boolean onScale(ScaleGestureDetector s){float n=Math.max(1f,Math.min(3f,large.getScaleX()*s.getScaleFactor()));large.setScaleX(n);large.setScaleY(n);return true;}});
        final float[] down={0,0};final boolean[] multi={false};
        large.setOnTouchListener(new View.OnTouchListener(){public boolean onTouch(View w,MotionEvent event){zoom.onTouchEvent(event);if(event.getActionMasked()==MotionEvent.ACTION_DOWN){down[0]=event.getX();down[1]=event.getY();multi[0]=false;}
          if(event.getPointerCount()>1)multi[0]=true;
          if(event.getActionMasked()==MotionEvent.ACTION_UP&&!multi[0]&&large.getScaleX()<=1.01f){float delta=event.getX()-down[0];if(Math.abs(delta)>Ui.dp(DetailActivity.this,72)&&Math.abs(delta)>Math.abs(event.getY()-down[1])){int n=page+(delta<0?1:-1);if(n>=0&&n<art.pages.size()){page=n;refresh.run();showPage();}}else if(Math.abs(delta)<Ui.dp(DetailActivity.this,12)&&Math.abs(event.getY()-down[1])<Ui.dp(DetailActivity.this,12)){int show=close.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE;close.setVisibility(show);indicator.setVisibility(show);}}
          return true;}});
        d.setContentView(v);if(d.getWindow()!=null){if(getIntent().getBooleanExtra("private_shelf",false)||"private".equals(bookmarkRestrict))d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);}
        d.show();refresh.run();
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
