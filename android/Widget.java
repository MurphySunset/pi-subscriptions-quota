package info.mourey.quotas;
import android.app.*;
import android.app.job.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.net.*;
import java.io.*;
import org.json.*;
import java.time.*;
import java.time.format.*;

public class Widget extends AppWidgetProvider {
 static final String AUTH="https://auth.openai.com", ID="app_EMoamEEZ73f0CkXaXp7hrann";
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("quota",0);}
 static synchronized SecretKey key() throws Exception {
  KeyStore s=KeyStore.getInstance("AndroidKeyStore");s.load(null);
  if(s.containsAlias("quota"))return (SecretKey)s.getKey("quota",null);
  KeyGenerator k=KeyGenerator.getInstance("AES","AndroidKeyStore");
  k.init(new KeyGenParameterSpec.Builder("quota",3).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());return k.generateKey();
 }
 static String b(byte[] data){return Base64.encodeToString(data,2);}
 static void save(Context c,String name,String value)throws Exception{
  Cipher e=Cipher.getInstance("AES/GCM/NoPadding");e.init(1,key());
  prefs(c).edit().putString(name,b(e.getIV())+":"+b(e.doFinal(value.getBytes("UTF-8")))).commit();
 }
 static String load(Context c,String name)throws Exception{
  String[] v=prefs(c).getString(name,"").split(":");
  Cipher d=Cipher.getInstance("AES/GCM/NoPadding");d.init(2,key(),new GCMParameterSpec(128,Base64.decode(v[0],2)));
  return new String(d.doFinal(Base64.decode(v[1],2)),"UTF-8");
 }
 static class Http extends IOException {int status;Http(int n){super("HTTP "+n);status=n;}}
 static JSONObject request(String url,String token,String body)throws Exception{
  HttpURLConnection h=(HttpURLConnection)new URL(url).openConnection();
  try{
   h.setInstanceFollowRedirects(false);h.setConnectTimeout(9000);h.setReadTimeout(12000);
   h.setRequestProperty("Accept","application/json");
   if(token!=null)h.setRequestProperty("Authorization","Bearer "+token);
   if(body!=null){h.setDoOutput(true);h.setRequestProperty("Content-Type",body.startsWith("{")?"application/json":"application/x-www-form-urlencoded");try(OutputStream o=h.getOutputStream()){o.write(body.getBytes("UTF-8"));}}
   int n=h.getResponseCode();if(n!=200)throw new Http(n);
   try(BufferedReader r=new BufferedReader(new InputStreamReader(h.getInputStream()))){StringBuilder s=new StringBuilder();String l;while((l=r.readLine())!=null)s.append(l);return new JSONObject(s.toString());}
  }finally{h.disconnect();}
 }
 static JSONObject codex(String t)throws Exception{return request("https://chatgpt.com/backend-api/wham/usage",t,null).getJSONObject("rate_limit");}
 static JSONObject get(Context c,String k)throws Exception{
  if(k.equals("go"))return request("https://opencode.ai/inference/go/v1/usage",load(c,k),null).getJSONObject("usage");
  JSONObject t=new JSONObject(load(c,k));
  try{return codex(t.getString("access_token"));}catch(Http e){if(e.status!=401)throw e;}
  JSONObject fresh=request(AUTH+"/oauth/token",null,new JSONObject().put("client_id",ID).put("grant_type","refresh_token").put("refresh_token",t.getString("refresh_token")).toString());
  if(!fresh.has("refresh_token"))fresh.put("refresh_token",t.getString("refresh_token"));save(c,k,fresh.toString());return codex(fresh.getString("access_token"));
 }
 static String format(JSONObject data,boolean go,boolean detail)throws Exception{
  StringBuilder s=new StringBuilder();int i=0;
  for(String name:go?new String[]{"rolling","weekly","monthly"}:new String[]{"primary_window","secondary_window"}){
   JSONObject w=data.optJSONObject(name);String label=new String[]{"5h","7j","mois"}[i++];if(w==null)continue;
   if(!go && w.has("limit_window_seconds")){long h=w.getLong("limit_window_seconds")/3600;label=h%24==0?h/24+"j":h+"h";}
   long left=Math.round(Math.max(0,Math.min(100,100-w.getDouble(go?"percent":"used_percent"))));
   if(s.length()>0)s.append(detail?"\n":"    ");s.append(label+"  "+left+"%");
   if(detail)try{Instant at=go?Instant.parse(w.getString("resetsAt")):Instant.ofEpochSecond(w.getLong("reset_at"));s.append("   ·   ↻ "+at.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM HH:mm")));}catch(Exception ignored){}
  }if(s.length()==0)throw new JSONException("quota");return s.toString();
 }
 static String error(Exception e){return e instanceof Http?e.getMessage():e instanceof IOException?"Réseau indisponible":e instanceof JSONException?"Réponse inattendue":"Reconnecter";}
 static synchronized void sync(Context c){
  SharedPreferences p=prefs(c);
  for(String k:new String[]{"go","ai"})if(p.contains(k)){
   try{JSONObject d=get(c,k);p.edit().putString(k+"row",format(d,k.equals("go"),false)).putString(k+"detail",format(d,k.equals("go"),true)).putString(k+"date",LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))).remove(k+"err").commit();}
   catch(Exception e){p.edit().putString(k+"err",error(e)).commit();}
  }draw(c);
 }
 static String line(Context c,String k,boolean detail){SharedPreferences p=prefs(c);String err=p.getString(k+"err",null);if(err!=null&&!detail)return err;return (err==null?"":err+"\n")+p.getString(k+(detail?"detail":"row"),p.contains(k)?"En attente":"À connecter")+(detail&&p.contains(k+"date")?"\nRelevé : "+p.getString(k+"date",""):"");}
 static void draw(Context c){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.card);
  v.setTextViewText(R.id.ai,"OpenAI     "+line(c,"ai",false));v.setTextViewText(R.id.go,"OpenCode\n"+line(c,"go",false));
  SharedPreferences p=prefs(c);String k=p.contains("godate")&&!p.contains("goerr")?"go":"ai";
  v.setTextViewText(R.id.time,"RESTE    •    "+p.getString(k+"date","Configurer")+"    ↗");
  v.setOnClickPendingIntent(R.id.card,PendingIntent.getActivity(c,0,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE));
  AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c,Widget.class),v);
 }
 public void onUpdate(Context c,AppWidgetManager m,int[] ids){draw(c);c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(71,new ComponentName(c,Sync.class)).setRequiredNetworkType(1).setPeriodic(1800000).build());}
 public void onDisabled(Context c){c.getSystemService(JobScheduler.class).cancel(71);}
}
