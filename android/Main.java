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
 volatile boolean polling;
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 TextView text(String s,int size,String color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.parseColor(color));t.setPadding(0,dp(6),0,dp(6));list.addView(t);return t;}
 Button button(String s,Runnable action){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setOnClickListener(v->action.run());list.addView(b);return b;}
 public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);scroll.setBackgroundColor(Color.parseColor("#101D2D"));
  scroll.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime());v.setPadding(dp(20)+a.left,a.top+dp(12),dp(20)+a.right,a.bottom+dp(16));return i;});setContentView(scroll);
  text("Quotas restants",28,"#FFFFFF");state=text("",14,"#BCCBDD");
  text("OpenAI  /  Codex",20,"#70F3CA");ai=text("",16,"#FFFFFF");
  login=button("Connexion ChatGPT par code",()->{polling=true;login.setEnabled(false);code.setText("Demande du code…");new Thread(this::connect).start();});
  code=text("",16,"#70F3CA");code.setTextIsSelectable(true);
  open=button("Saisir le code sur auth.openai.com",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(AUTH+"/codex/device")));}catch(Exception e){code.append("\nhttps://auth.openai.com/codex/device");}});open.setVisibility(8);
  text("OpenCode  /  Go",20,"#AFBAFF");go=text("",16,"#FFFFFF");
  input=new EditText(this);input.setHint("Clé API OpenCode");input.setInputType(129);input.setSingleLine(true);input.setSaveEnabled(false);input.setImportantForAutofill(2);list.addView(input);
  button("Enregistrer la clé",()->{String value=input.getText().toString().trim();if(!value.startsWith("oc_")){input.setError("Clé OpenCode attendue");return;}input.setText("");new Thread(()->{try{synchronized(Widget.class){save(this,"go",value);clearCache("go");}runOnUiThread(this::refresh);}catch(Exception e){runOnUiThread(()->state.setText(error(e)));}}).start();});
  button("Actualiser",this::refresh);button("Ajouter le widget",()->{if(!AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this,Widget.class),null,null))state.setText("Appui long sur l’accueil → Widgets → Quotas");});
  button("Déconnecter les deux comptes",()->new AlertDialog.Builder(this).setMessage("Effacer les accès et les relevés locaux ?").setNegativeButton("Annuler",null).setPositiveButton("Effacer",(d,w)->{polling=false;new Thread(()->{synchronized(Widget.class){prefs(this).edit().clear().commit();draw(this);}runOnUiThread(this::show);}).start();}).show());
  show();refresh();
 }
 void clearCache(String k){prefs(this).edit().remove(k+"row").remove(k+"detail").remove(k+"date").remove(k+"err").commit();}
 void show(){ai.setText(line(this,"ai",true));go.setText(line(this,"go",true));state.setText("↻ Réinitialisation en heure locale");}
 void refresh(){state.setText("Actualisation…");new Thread(()->{sync(this);runOnUiThread(this::show);}).start();}
 protected void onDestroy(){polling=false;super.onDestroy();}
 void connect(){try{
  String base=AUTH+"/api/accounts/deviceauth/";
  JSONObject d=request(base+"usercode",null,new JSONObject().put("client_id",ID).toString());String user=d.optString("user_code",d.optString("usercode"));
  runOnUiThread(()->{code.setText(user+"   ·   Ne partagez pas ce code");open.setVisibility(0);});
  long end=System.currentTimeMillis()+900000;
  while(polling&&System.currentTimeMillis()<end){Thread.sleep(Math.max(3,d.optInt("interval",5))*1000L);if(!polling)return;JSONObject auth;
   try{auth=request(base+"token",null,new JSONObject().put("device_auth_id",d.getString("device_auth_id")).put("user_code",user).toString());}catch(Http e){if(e.status==403||e.status==404)continue;throw e;}
   JSONObject token=request(AUTH+"/oauth/token",null,"grant_type=authorization_code&client_id="+ID+"&redirect_uri="+Uri.encode(AUTH+"/deviceauth/callback")+"&code="+Uri.encode(auth.getString("authorization_code"))+"&code_verifier="+Uri.encode(auth.getString("code_verifier")));
   synchronized(Widget.class){if(!polling)return;save(this,"ai",token.toString());clearCache("ai");}runOnUiThread(()->{code.setText("");refresh();});return;
  }runOnUiThread(()->code.setText("Code expiré ou annulé"));
 }catch(Exception e){runOnUiThread(()->code.setText(error(e)));}finally{runOnUiThread(()->{login.setEnabled(true);open.setVisibility(8);});}}
}
