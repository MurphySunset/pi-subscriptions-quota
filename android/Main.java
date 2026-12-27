package info.mourey.quotas;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.*;
import android.view.*;
import android.net.Uri;
import org.json.*;
import static info.mourey.quotas.Widget.*;
public class Main extends Activity {
 LinearLayout list;TextView ai,go,state,code;EditText input;Button login,open;
 LinearLayout aiRows,goRows; Button cancel; boolean active; static final java.util.concurrent.ExecutorService authQueue=java.util.concurrent.Executors.newSingleThreadExecutor();
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 TextView text(String s,int size,String color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.parseColor(color));t.setPadding(0,dp(6),0,dp(6));list.addView(t);return t;}
 Button button(String s,Runnable action){Button b=new Button(this);b.setAllCaps(false);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff343436));b.setText(s);b.setOnClickListener(v->action.run());list.addView(b);return b;}
 public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);scroll.setBackgroundColor(Color.parseColor("#1C1C1E"));
  scroll.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime());v.setPadding(dp(20)+a.left,a.top+dp(12),dp(20)+a.right,a.bottom+dp(16));return i;});setContentView(scroll);
  text("Quotas restants",28,"#FFFFFF");state=text("",14,"#BBB9B6");
  text("OpenAI  /  Codex",20,"#F1EFEA");aiRows=panel();ai=text("",13,"#BBB9B6");
  login=button("Connexion ChatGPT par code",()->check(true));
  code=text("",16,"#F1EFEA");code.setTextIsSelectable(true);
  open=button("Saisir le code sur auth.openai.com",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(AUTH+"/codex/device")));}catch(Exception e){code.append("\nhttps://auth.openai.com/codex/device");}});open.setVisibility(8);
  cancel=button("Annuler la demande",()->{authQueue.execute(()->{prefs(this).edit().remove("pending").commit();runOnUiThread(()->finishAuth("Demande annulée"));});});cancel.setVisibility(8);
  text("OpenCode  /  Go",20,"#F1EFEA");goRows=panel();go=text("",13,"#BBB9B6");
  input=new EditText(this);input.setHint("Clé API OpenCode");input.setInputType(129);input.setSingleLine(true);input.setSaveEnabled(false);input.setImportantForAutofill(2);list.addView(input);
  button("Enregistrer la clé",()->{String value=input.getText().toString().trim();if(!value.startsWith("oc_")){input.setError("Clé OpenCode attendue");return;}input.setText("");new Thread(()->{try{synchronized(Widget.class){save(this,"go",value);clearCache("go");}runOnUiThread(this::refresh);}catch(Exception e){runOnUiThread(()->state.setText(error(e)));}}).start();});
  button("Actualiser",this::refresh);button("Ajouter le widget",()->{if(!AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this,Widget.class),null,null))state.setText("Appui long sur l’accueil → Widgets → Quotas");});
  button("Déconnecter les deux comptes",()->new AlertDialog.Builder(this).setMessage("Effacer les accès et les relevés locaux ?").setNegativeButton("Annuler",null).setPositiveButton("Effacer",(d,w)->{authQueue.execute(()->{synchronized(Widget.class){prefs(this).edit().clear().commit();draw(this);}runOnUiThread(()->finishAuth(""));});}).show());
  show();refresh();
 }
 void clearCache(String k){prefs(this).edit().remove(k+"data").remove(k+"row").remove(k+"detail").remove(k+"date").remove(k+"err").commit();}
 LinearLayout panel(){LinearLayout p=new LinearLayout(this);list.addView(p);return p;}
 void render(String k,LinearLayout panel,TextView info){
  SharedPreferences p=prefs(this);panel.removeAllViews();panel.addView(meters(this,k,false).apply(this,panel));
  String status=p.contains(k)?(k.equals("ai")?"ChatGPT connecté":"Clé enregistrée"):"À connecter";
  if(p.contains(k+"err"))status+=" · Quotas indisponibles : "+p.getString(k+"err","");
  else if(p.contains(k+"date"))status+=" · Relevé le "+p.getString(k+"date","");
  info.setText(status);
 }
 void show(){render("ai",aiRows,ai);render("go",goRows,go);state.setText("↻ Réinitialisation en heure locale");}
 void refresh(){state.setText("Actualisation…");new Thread(()->{sync(this);runOnUiThread(this::show);}).start();}
 final Runnable poll=()->check(false);
 protected void onResume(){super.onResume();active=true;show();check(false);}
 protected void onPause(){active=false;code.removeCallbacks(poll);super.onPause();}
 void finishAuth(String msg){code.removeCallbacks(poll);code.setText(msg);open.setVisibility(8);cancel.setVisibility(8);login.setEnabled(true);login.setText(prefs(this).contains("ai")?"Changer de compte ChatGPT":"Connexion ChatGPT par code");show();}
 void check(boolean start){
  code.removeCallbacks(poll);login.setEnabled(false);
  if(start)code.setText("Demande du code…");
  authQueue.execute(()->{
   String base=AUTH+"/api/accounts/deviceauth/";
   SharedPreferences p=prefs(this);
   String step="Demande du code";
   try{
    if(!p.contains("pending")){
     if(!start){runOnUiThread(()->finishAuth(""));return;}
     JSONObject d=request(base+"usercode",null,new JSONObject().put("client_id",ID).toString());
     d.put("end",System.currentTimeMillis()+900000);d.put("next",System.currentTimeMillis()+5000);save(this,"pending",d.toString());
    }
    JSONObject d=new JSONObject(load(this,"pending"));String user=d.optString("user_code",d.optString("usercode"));
    if(System.currentTimeMillis()>=d.getLong("end")){p.edit().remove("pending").commit();runOnUiThread(()->finishAuth("Code expiré. Relancez la connexion."));return;}
    long delay=Math.max(3000,d.optInt("interval",5)*1000L);
    step="Vérification ChatGPT";
    JSONObject auth=d.optJSONObject("grant");
    if(auth==null&&System.currentTimeMillis()>=d.getLong("next")){
     try{auth=request(base+"token",null,new JSONObject().put("device_auth_id",d.getString("device_auth_id")).put("user_code",user).toString());d.put("grant",auth);}
     catch(Http e){if(e.status!=403&&e.status!=404)throw e;d.put("next",System.currentTimeMillis()+delay);}
     save(this,"pending",d.toString());
    }
    if(auth==null){runOnUiThread(()->{
     code.setText(user+"\nAprès validation, revenez ici. Vérification automatique en cours…");open.setVisibility(0);cancel.setVisibility(0);login.setEnabled(true);login.setText("Vérifier la connexion");code.removeCallbacks(poll);if(active)code.postDelayed(poll,Math.max(500,d.optLong("next")-System.currentTimeMillis()));});return;}
    step="Échange du code";
    JSONObject token=request(AUTH+"/oauth/token",null,"grant_type=authorization_code&client_id="+ID+"&redirect_uri="+Uri.encode(AUTH+"/deviceauth/callback")+"&code="+Uri.encode(auth.getString("authorization_code"))+"&code_verifier="+Uri.encode(auth.getString("code_verifier")));
    token.getString("access_token");step="Enregistrement sécurisé";
    synchronized(Widget.class){save(this,"ai",token.toString());clearCache("ai");p.edit().remove("pending").commit();}
    runOnUiThread(()->{finishAuth("✓ Connexion ChatGPT confirmée");refresh();});
   }catch(Exception e){String msg=step+" : "+error(e);runOnUiThread(()->{code.setText(msg);login.setEnabled(true);if(p.contains("pending")){cancel.setVisibility(0);login.setText("Réessayer la vérification");}});}
  });
 }
}
