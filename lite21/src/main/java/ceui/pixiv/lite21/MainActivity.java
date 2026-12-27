package ceui.pixiv.lite21;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private final ExecutorService requests=Executors.newSingleThreadExecutor();
    private final ArrayList<Artwork> items=new ArrayList<>();
    private final HashSet<Long> seen=new HashSet<>();
    private PixivApi api;
    private Images images;
    private GridView grid;
    private FeedAdapter adapter;
    private TextView account,status,heading;
    private EditText search;
    private LinearLayout loginBox,feedBox;
    private Button more,login,filterButton,publicShelf,privateShelf,tagButton,ageButton;
    private LinearLayout searchRow,shelfRow;
    private SearchOptions filter=new SearchOptions();
    private String restrict="public",bookmarkTag=null;
    
    private String next,baseUrl,mode="推荐";
    private boolean loading,authBusy;
    private int generation;

    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);api=PixivApi.get(this);images=new Images();
        buildView();updateAccount();if(!handleCallback(getIntent())&&api.loggedIn())openFeed("推荐",null);
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleCallback(intent);}
    private void buildView(){
        LinearLayout root=Ui.column(this);root.setBackgroundColor(Ui.PAPER);root.setFitsSystemWindows(true);
        LinearLayout header=Ui.row(this);header.setBackgroundColor(Ui.WHITE);Ui.pad(header,12);header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout brand=Ui.column(this);brand.addView(Ui.text(this,"PixShaft Lite",21,Ui.INK,true));
        account=Ui.text(this,"Android 5.0 · 独立精简版",12,Ui.MUTED,false);brand.addView(account);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        login=Ui.button(this,"登录");header.addView(login);
        login.setOnClickListener(new View.OnClickListener(){public void onClick(View v){accountDialog();}});
        root.addView(header);
        loginBox=Ui.column(this);Ui.pad(loginBox,24);
        loginBox.addView(Ui.text(this,"浏览插画与漫画",24,Ui.INK,true));
        TextView why=Ui.text(this,"使用你的 Pixiv 账号登录，直接连接 Pixiv。\n不包含广告、社区服务、遥测、AI 推理或原生库。\n精简版默认仅显示普通全年龄作品。",15,Ui.MUTED,false);why.setPadding(0,Ui.dp(this,12),0,Ui.dp(this,20));loginBox.addView(why);
        Button browser=Ui.button(this,"在浏览器登录 Pixiv");loginBox.addView(browser);
        browser.setOnClickListener(new View.OnClickListener(){public void onClick(View v){beginLogin();}});
        Button token=Ui.button(this,"使用自己的 refresh token（可选）");loginBox.addView(token);
        token.setOnClickListener(new View.OnClickListener(){public void onClick(View v){askRefresh();}});
        root.addView(loginBox,new LinearLayout.LayoutParams(-1,-2));
        feedBox=Ui.column(this);
        LinearLayout nav=Ui.row(this);nav.setBackgroundColor(Ui.WHITE);
        for(final String title:new String[]{"推荐","排行榜","搜索","收藏"}){
            Button b=Ui.button(this,title);nav.addView(b,new LinearLayout.LayoutParams(0,Ui.dp(this,48),1));
            b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
                if("搜索".equals(title)){mode=title;heading.setText(title);searchRow.setVisibility(View.VISIBLE);shelfRow.setVisibility(View.GONE);generation++;loading=false;next=null;baseUrl=null;items.clear();seen.clear();adapter.notifyDataSetChanged();getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);status.setText("输入关键词或选择高级筛选");more.setText("输入关键词");more.setEnabled(false);search.requestFocus();}
                else openFeed(title,null);
            }});
        }
        feedBox.addView(nav);
        searchRow=Ui.row(this);Ui.pad(searchRow,6);
        search=new EditText(this);search.setSingleLine(true);search.setHint("画作、标签或作者");search.setTextSize(16);
        searchRow.addView(search,new LinearLayout.LayoutParams(0,-2,1));Button submit=Ui.button(this,"查找");searchRow.addView(submit);
        filterButton=Ui.button(this,"筛选");searchRow.addView(filterButton);
        filterButton.setOnClickListener(new View.OnClickListener(){public void onClick(View v){FilterSheet.show(MainActivity.this,filter,new FilterSheet.Apply(){public void apply(SearchOptions o){filter=o;updateRatingLabel();String q=search.getText().toString().trim();if(!q.isEmpty())openFeed("搜索",q);else if(baseUrl!=null){generation++;baseUrl=null;next=null;loading=false;items.clear();seen.clear();adapter.notifyDataSetChanged();status.setText("输入关键词或选择高级筛选");more.setEnabled(false);}}});}});
        submit.setOnClickListener(new View.OnClickListener(){public void onClick(View v){String q=search.getText().toString().trim();if(!q.isEmpty())openFeed("搜索",q);}});
        search.setOnEditorActionListener(new TextView.OnEditorActionListener(){public boolean onEditorAction(TextView v,int id,android.view.KeyEvent event){if(id!=0||event!=null){String q=search.getText().toString().trim();if(!q.isEmpty())openFeed("搜索",q);return true;}return false;}});
        feedBox.addView(searchRow);searchRow.setVisibility(View.GONE);
        shelfRow=Ui.row(this);Ui.pad(shelfRow,6);
        publicShelf=Ui.button(this,"公开");privateShelf=Ui.button(this,"私人");tagButton=Ui.button(this,"全部标签");
        shelfRow.addView(publicShelf,new LinearLayout.LayoutParams(0,-2,1));shelfRow.addView(privateShelf,new LinearLayout.LayoutParams(0,-2,1));shelfRow.addView(tagButton,new LinearLayout.LayoutParams(0,-2,1));
        publicShelf.setOnClickListener(new View.OnClickListener(){public void onClick(View v){switchShelf("public");}});privateShelf.setOnClickListener(new View.OnClickListener(){public void onClick(View v){switchShelf("private");}});tagButton.setOnClickListener(new View.OnClickListener(){public void onClick(View v){chooseTag();}});
        feedBox.addView(shelfRow);shelfRow.setVisibility(View.GONE);
        LinearLayout titleRow=Ui.row(this);Ui.pad(titleRow,8);heading=Ui.text(this,"推荐",17,Ui.INK,true);
        titleRow.addView(heading,new LinearLayout.LayoutParams(0,-2,1));Button refresh=Ui.button(this,"刷新");
        refresh.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(baseUrl!=null)reset(baseUrl);}});
        ageButton=Ui.button(this,"全年龄");ageButton.setContentDescription("年龄分级");ageButton.setOnClickListener(new View.OnClickListener(){public void onClick(View v){chooseAgeRating();}});titleRow.addView(ageButton);titleRow.addView(refresh);feedBox.addView(titleRow);
        grid=new GridView(this);grid.setNumColumns(2);grid.setHorizontalSpacing(Ui.dp(this,6));grid.setVerticalSpacing(Ui.dp(this,6));Ui.pad(grid,6);grid.setClipToPadding(false);grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        adapter=new FeedAdapter();grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener(){public void onItemClick(AdapterView<?> parent,View view,int i,long id){Intent intent=new Intent(MainActivity.this,DetailActivity.class);intent.putExtra("id",items.get(i).id);intent.putExtra("age_rating",filter.age.name());intent.putExtra("private_shelf","收藏".equals(mode)&&"private".equals(restrict));startActivityForResult(intent,12);}});
        grid.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){}
            public void onScroll(AbsListView v,int first,int visible,int total){if(!loading&&next!=null&&total>0&&first+visible>=total-4)load(next);}});
        feedBox.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        status=Ui.text(this,"",13,Ui.MUTED,false);Ui.pad(status,8);feedBox.addView(status);
        more=Ui.button(this,"加载更多");more.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(next!=null)load(next);else if(baseUrl!=null)reset(baseUrl);}});
        feedBox.addView(more);root.addView(feedBox,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
    }
    private void updateAccount(){
        boolean yes=api.loggedIn();loginBox.setVisibility(yes?View.GONE:View.VISIBLE);feedBox.setVisibility(yes?View.VISIBLE:View.GONE);
        login.setText(yes?"账号":"登录");account.setText(yes?api.userName()+" · "+filter.age.label:"Android 5.0 · 独立精简版");
    }
    private void accountDialog(){
        if(!api.loggedIn()){beginLogin();return;}
        new AlertDialog.Builder(this).setTitle(api.userName()).setItems(new String[]{"返回","退出本机账号"},
          new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int i){
            if(i==1){generation++;items.clear();seen.clear();next=null;loading=false;api.logout();adapter.notifyDataSetChanged();getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);restrict="public";bookmarkTag=null;filter=new SearchOptions();updateRatingLabel();updateAccount();}
          }}).show();
    }
    private void beginLogin(){
        if(authBusy)return;
        try{String uri=api.beginLogin();startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(uri)));}
        catch(Exception e){Ui.error(this,"无法启动安全登录，请检查系统浏览器和设备的密钥存储。");}
    }
    private void askRefresh(){
        if(authBusy)return;
        final EditText t=new EditText(this);t.setSingleLine(true);t.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);t.setHint("仅在本机填写");
        new AlertDialog.Builder(this).setTitle("自己的刷新令牌").setMessage("仅发送到 Pixiv OAuth 官方服务器，不使用第三方账号服务。").setView(t)
          .setNegativeButton("取消",null).setPositiveButton("登录",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int i){
            final String value=t.getText().toString();t.setText("");auth(new Job(){public void run()throws Exception{api.importRefresh(value);}});
          }}).show();
    }
    private interface Job{void run()throws Exception;}
    private boolean handleCallback(Intent intent){
        Uri uri=intent==null?null:intent.getData();
        if(uri==null||!"pixiv".equals(uri.getScheme())||!"account".equals(uri.getHost())||!"/login".equals(uri.getPath()))return false;
        final Uri cb=uri;setIntent(new Intent(this,MainActivity.class));auth(new Job(){public void run()throws Exception{api.finishLogin(cb);}});return true;
    }
    private void auth(final Job job){
        if(authBusy)return;authBusy=true;login.setEnabled(false);login.setText("登录中");
        requests.execute(new Runnable(){public void run(){String error=null;try{job.run();}catch(Exception e){error=Ui.safeError(e);}
          final String problem=error;runOnUiThread(new Runnable(){public void run(){
            if(isFinishing()||isDestroyed())return;authBusy=false;login.setEnabled(true);updateAccount();
            if(problem==null)openFeed("推荐",null);else Ui.error(MainActivity.this,problem);
          }});}});
    }
    private void openFeed(String title,String query){
        if(!api.loggedIn())return;mode=title;heading.setText(title);updateRatingLabel();
        searchRow.setVisibility("搜索".equals(title)?View.VISIBLE:View.GONE);shelfRow.setVisibility("收藏".equals(title)?View.VISIBLE:View.GONE);
        if("收藏".equals(title)&&"private".equals(restrict))getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if("推荐".equals(title))reset(PixivApi.url("v1/illust/recommended","filter","for_android","include_privacy_policy","true","include_ranking_illusts","false"));
        else if("排行榜".equals(title))reset(PixivApi.url("v1/illust/ranking","filter","for_android","mode","day"));
        else if("收藏".equals(title)){long id=api.userId();if(id<=0){Ui.error(this,"暂未取得账号信息，请重新登录");return;}heading.setText("private".equals(restrict)?"私人收藏":"公开收藏");publicShelf.setText("public".equals(restrict)?"● 公开":"公开");privateShelf.setText("private".equals(restrict)?"● 私人":"私人");tagButton.setText(bookmarkTag==null?"全部标签":bookmarkTag);reset(bookmarkUrl(id,restrict,bookmarkTag));}
        else if(query!=null)reset(filter.url(query));
    }
    private void updateRatingLabel(){
        if(ageButton!=null)ageButton.setText(filter.age.label);
        if(filterButton!=null)filterButton.setText(filter.count()==0?"筛选":"筛选 "+filter.count());
        if(account!=null&&api.loggedIn())account.setText(api.userName()+" · "+filter.age.label);
    }
    private void chooseAgeRating(){
        new AlertDialog.Builder(this).setTitle("年龄分级").setSingleChoiceItems(AgeRating.labels(),filter.age.ordinal(),
          new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int index){
            AgeRating nextAge=AgeRating.values()[index];d.dismiss();if(nextAge==filter.age)return;
            filter.age=nextAge;updateRatingLabel();if(baseUrl!=null)reset(baseUrl);
        }}).setNegativeButton("取消",null).show();
    }
    static String bookmarkUrl(long id,String restrict,String tag){
        if(!"public".equals(restrict)&&!"private".equals(restrict))throw new IllegalArgumentException("restrict");
        if(tag==null)return PixivApi.url("v1/user/bookmarks/illust","user_id",""+id,"restrict",restrict,"filter","for_android");
        return PixivApi.url("v1/user/bookmarks/illust","user_id",""+id,"restrict",restrict,"filter","for_android","tag",tag);
    }
    private void switchShelf(String nextShelf){restrict=nextShelf;bookmarkTag=null;openFeed("收藏",null);}
    private void chooseTag(){
        if(!api.loggedIn()||api.userId()<=0)return;final String shelf=restrict;final int ticket=generation;
        tagButton.setEnabled(false);
        requests.execute(new Runnable(){public void run(){final ArrayList<String> labels=new ArrayList<>(),values=new ArrayList<>();labels.add("全部标签");values.add(null);String error=null;
           try{String url=PixivApi.url("v1/user/bookmark-tags/illust","user_id",""+api.userId(),"restrict",shelf);
              Set<String> visited=new HashSet<>();
              while(url!=null&&visited.add(url)&&visited.size()<=30){
                 JSONObject j=api.getJson(url);JSONArray tags=j.optJSONArray("bookmark_tags");if(tags!=null)for(int i=0;i<tags.length();i++){JSONObject t=tags.optJSONObject(i);if(t==null)continue;String name=t.optString("name");if(!name.isEmpty()&&!values.contains(name)){values.add(name);labels.add(name+" · "+t.optInt("count"));}}
                 url=j.optString("next_url","");if(url.isEmpty()||"null".equals(url))url=null;
              }
           }catch(Exception e){error=Ui.safeError(e);}final String problem=error;
           runOnUiThread(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;tagButton.setEnabled(true);if(ticket!=generation||!shelf.equals(restrict))return;if(problem!=null){Ui.error(MainActivity.this,problem);return;}
               AlertDialog tagDialog=new AlertDialog.Builder(MainActivity.this).setTitle("private".equals(shelf)?"私人收藏夹":"公开收藏夹").setItems(labels.toArray(new String[0]),new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int i){bookmarkTag=values.get(i);openFeed("收藏",null);}}).create();if("private".equals(shelf)&&tagDialog.getWindow()!=null)tagDialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);tagDialog.show();
           }});
        }});
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==12&&result==RESULT_OK&&"收藏".equals(mode)&&baseUrl!=null)reset(baseUrl);}
    private void reset(String url){
        generation++;loading=false;next=null;baseUrl=url;seen.clear();items.clear();adapter.notifyDataSetChanged();grid.setSelection(0);load(url);
    }
    private void load(final String url){
        if(loading||url==null||!api.loggedIn())return;
        loading=true;final int ticket=generation;final SearchOptions activeFilter="搜索".equals(mode)?filter:null;final AgeRating activeAge=filter.age;status.setText("正在加载…");more.setEnabled(false);
        requests.execute(new Runnable(){public void run(){
            final ArrayList<Artwork> page=new ArrayList<>();String after=null,problem=null;
            try{JSONObject response=api.getJson(url);JSONArray list=response.optJSONArray("illusts");if(list!=null)for(int i=0;i<list.length();i++){
                    JSONObject j=list.optJSONObject(i);if(j!=null&&(activeFilter==null?Artwork.show(j,activeAge):activeFilter.accepts(j)))page.add(new Artwork(j));}
                after=response.optString("next_url","");if(after.isEmpty()||"null".equals(after)||after.equals(url))after=null;
                if(after!=null)PixivApi.validateApi(after);
            }catch(Exception e){problem=Ui.safeError(e);}
            final String upcoming=after,error=problem;
            runOnUiThread(new Runnable(){public void run(){
                if(isFinishing()||isDestroyed()||ticket!=generation)return;
                loading=false;more.setEnabled(true);
                if(error!=null){next=url;status.setText(error);more.setText("重试");return;}
                for(Artwork a:page)if(seen.add(a.id))items.add(a);
                next=upcoming;adapter.notifyDataSetChanged();status.setText(items.isEmpty()?(next==null?"没有符合条件的作品":"本页无符合条件的作品 · 可加载更多"):items.size()+" 件作品");more.setText(next==null?"刷新":"加载更多");
            }});
        }});
    }
    @Override protected void onDestroy(){generation++;requests.shutdownNow();images.close();super.onDestroy();}
    private final class FeedAdapter extends BaseAdapter{
        public int getCount(){return items.size();}public Object getItem(int i){return items.get(i);}public long getItemId(int i){return items.get(i).id;}
        public View getView(int pos,View convert,ViewGroup parent){
            Cell cell;
            if(convert==null){
                cell=new Cell();LinearLayout box=Ui.column(MainActivity.this);box.setBackground(Ui.rounded(MainActivity.this,Ui.WHITE,16));
                cell.image=new ImageView(MainActivity.this);cell.image.setScaleType(ImageView.ScaleType.CENTER_CROP);cell.image.setBackground(Ui.rounded(MainActivity.this,0xFFE9E5F2,16));cell.image.setClipToOutline(true);
                box.addView(cell.image,new LinearLayout.LayoutParams(-1,Ui.dp(MainActivity.this,168)));
                cell.title=Ui.text(MainActivity.this,"",14,Ui.INK,true);cell.title.setSingleLine(true);cell.title.setEllipsize(android.text.TextUtils.TruncateAt.END);Ui.pad(cell.title,5);box.addView(cell.title);
                cell.artist=Ui.text(MainActivity.this,"",12,Ui.MUTED,false);cell.artist.setSingleLine(true);cell.artist.setEllipsize(android.text.TextUtils.TruncateAt.END);Ui.pad(cell.artist,5);box.addView(cell.artist);
                box.setTag(cell);convert=box;
            }else cell=(Cell)convert.getTag();
            Artwork art=items.get(pos);cell.title.setText(art.title+(art.pages.size()>1?" · "+art.pages.size()+"P":""));cell.artist.setText(art.artist+" · "+AgeRating.classificationLabel(art.ageCode));
            images.load(art.small,cell.image,Ui.dp(MainActivity.this,200));return convert;
        }
    }
    static final class Cell{ImageView image;TextView title,artist;}
}
