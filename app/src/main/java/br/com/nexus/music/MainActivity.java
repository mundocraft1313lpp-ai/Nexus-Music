package br.com.nexus.music;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.C;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import java.io.*;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.concurrent.*;

@androidx.media3.common.util.UnstableApi
public final class MainActivity extends Activity {
    private static final int BG=0xff090d12,PANEL=0xff151d25,GREEN=0xff4ade80,TEXT=0xffeef3f5,MUTED=0xffa9b7c4;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService searches=Executors.newSingleThreadExecutor(), downloads=Executors.newSingleThreadExecutor();
    private Library library; private LinearLayout root,body,rows; private EditText query; private TextView status,now,clock; private Button play; private SeekBar seek;
    private MediaController controller; private ListenableFuture<MediaController> connection;
    private List<Catalog.Track> results=new ArrayList<>(); private final Set<String> downloading=new HashSet<>();
    private int tab=0, searchVersion=0; private boolean closed=false,visible=false,seeking=false,importing=false;
    private final Runnable ticker=new Runnable(){public void run(){if(visible&&!closed){updatePlayer();handler.postDelayed(this,1000);}}};
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable round(int color,int r){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(r));return d;}
    private TextView text(String s,int color,float size){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);return t;}
    private Button button(String s,Runnable action,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(primary?BG:GREEN);b.setBackground(round(primary?GREEN:PANEL,12));b.setMinWidth(0);b.setMinimumWidth(0);b.setMinimumHeight(0);b.setPadding(dp(9),dp(3),dp(9),dp(3));b.setOnClickListener(v->action.run());return b;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void addButton(LinearLayout l,String s,Runnable action,boolean primary){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(44),1);p.setMargins(dp(3),dp(3),dp(3),dp(3));l.addView(button(s,action,primary),p);}
    @Override public void onCreate(Bundle state){super.onCreate(state);library=new Library(this);buildUi();render();connectPlayer();}
    private void connectPlayer(){
        connection=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,PlaybackService.class))).buildAsync();
        connection.addListener(()->{if(closed)return;try{controller=connection.get();controller.addListener(new Player.Listener(){@Override public void onEvents(Player p,Player.Events e){updatePlayer();}@Override public void onPlayerError(androidx.media3.common.PlaybackException e){say("Falha de reprodução: "+e.getErrorCodeName());}});updatePlayer();}catch(Exception e){say("Não foi possível conectar ao player.");}},this::runOnUiThread);
    }
    private void buildUi(){
        root=vertical();root.setBackgroundColor(BG);root.setPadding(dp(12),dp(8),dp(12),dp(8));root.setFocusableInTouchMode(true);
        LinearLayout brand=horizontal();TextView name=text("NEXUS",GREEN,27);name.setTypeface(Typeface.DEFAULT,Typeface.BOLD);brand.addView(name);TextView sub=text("  MUSIC  /  1.0.2",MUTED,12);brand.addView(sub,new LinearLayout.LayoutParams(0,-2,1));brand.addView(button("Ajustes",this::settings,false),new LinearLayout.LayoutParams(dp(76),dp(42)));root.addView(brand);
        LinearLayout tabs=horizontal();addButton(tabs,"Buscar",()->switchTab(0),false);addButton(tabs,"Offline",()->switchTab(1),false);addButton(tabs,"Favoritos",()->switchTab(2),false);root.addView(tabs);
        body=vertical();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout player=vertical();player.setPadding(dp(12),dp(8),dp(12),dp(8));player.setBackground(round(PANEL,16));
        now=text("Nenhuma faixa em reprodução",TEXT,15);now.setMaxLines(2);now.setTypeface(Typeface.DEFAULT,Typeface.BOLD);player.addView(now);
        seek=new SeekBar(this);seek.setMax(1000);player.addView(seek,new LinearLayout.LayoutParams(-1,dp(28)));seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){seeking=true;}public void onStopTrackingTouch(SeekBar b){if(controller!=null&&controller.getDuration()>0)controller.seekTo(controller.getDuration()*b.getProgress()/1000);seeking=false;}public void onProgressChanged(SeekBar b,int p,boolean user){}});
        clock=text("0:00 / 0:00",MUTED,11);player.addView(clock);LinearLayout actions=horizontal();addButton(actions,"Anterior",()->{if(controller!=null)controller.seekToPreviousMediaItem();},false);play=button("Reproduzir",()->{if(controller!=null&&controller.getMediaItemCount()>0){if(controller.isPlaying())controller.pause();else controller.play();}},true);actions.addView(play,new LinearLayout.LayoutParams(0,dp(44),1.3f));addButton(actions,"Próxima",()->{if(controller!=null)controller.seekToNextMediaItem();},false);player.addView(actions);root.addView(player);setContentView(root);root.requestFocus();
    }
    private void switchTab(int t){tab=t;render();}
    private boolean onlyDownloads=true;
    private String lastQuery="";private String lastStatus="Audius • pesquise músicas para baixar.";
    private void render(){body.removeAllViews();if(tab==0){LinearLayout search=horizontal();query=new EditText(this);query.setSingleLine(true);query.setTextColor(TEXT);query.setHintTextColor(MUTED);query.setTextSize(15);query.setHint("Música ou artista");query.setText(lastQuery);query.setPadding(dp(10),0,dp(10),0);query.setBackground(round(PANEL,12));query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);query.setOnEditorActionListener((v,a,e)->{if(a==EditorInfo.IME_ACTION_SEARCH){search();return true;}return false;});search.addView(query,new LinearLayout.LayoutParams(0,dp(48),1));search.addView(button("Buscar",this::search,true),new LinearLayout.LayoutParams(dp(76),dp(48)));body.addView(search);LinearLayout discover=horizontal();addButton(discover,"Buscar no YouTube",()->{String q=query.getText().toString().trim();if(!q.isEmpty())open("https://www.youtube.com/results?search_query="+Uri.encode(q));},false);body.addView(discover);CheckBox filter=new CheckBox(this);filter.setText("Somente músicas para baixar");filter.setTextColor(TEXT);filter.setChecked(onlyDownloads);filter.setOnCheckedChangeListener((v,checked)->{onlyDownloads=checked;if(query!=null&&!query.getText().toString().trim().isEmpty())search();});body.addView(filter);}
        else {TextView title=text(tab==1?"Sua biblioteca offline":"Suas faixas favoritas",TEXT,20);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);body.addView(title);if(tab==1){LinearLayout bar=horizontal();addButton(bar,"Importar áudio",this::importAudio,true);addButton(bar,"Tocar tudo",this::playOffline,false);body.addView(bar);}}
        status=text(tab==0?lastStatus:(tab==1?"Arquivos no aparelho • sem internet":"Favoritos salvos neste aparelho"),MUTED,12);status.setPadding(0,dp(6),0,dp(8));body.addView(status);ScrollView sc=new ScrollView(this);rows=vertical();sc.addView(rows);body.addView(sc,new LinearLayout.LayoutParams(-1,0,1));renderRows();}
    private void renderRows(){if(rows==null)return;rows.removeAllViews();List<Catalog.Track> list=tab==0?results:library.list(tab==1?"offline":"favorites");if(list.isEmpty()){TextView empty=text(tab==0?"Os resultados aparecem aqui.":"Sua lista está vazia.",MUTED,15);empty.setPadding(dp(6),dp(20),0,0);rows.addView(empty);return;}for(Catalog.Track t:list){LinearLayout card=vertical();card.setPadding(dp(10),dp(10),dp(10),dp(8));card.setBackground(round(PANEL,14));TextView title=text(t.title,TEXT,16);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);card.addView(title);TextView artist=text(t.artist,MUTED,12);artist.setMaxLines(3);card.addView(artist);boolean discovery=t.id.startsWith("itunes-")||t.id.startsWith("mb-");TextView source=text(library.offline(t)?"● Disponível offline":discovery?(t.id.startsWith("itunes-")?"iTunes":"MusicBrainz")+" • consulta, sem download":t.id.startsWith("audius-")?"Audius • "+(t.download.isEmpty()?"streaming":"download liberado"):t.id.startsWith("jamendo-")?"Jamendo • "+(t.download.isEmpty()?"streaming":"download permitido"):"Wikimedia Commons",discovery?MUTED:GREEN,11);card.addView(source);LinearLayout bar=horizontal();if(discovery){addButton(bar,"YouTube",()->open("https://www.youtube.com/results?search_query="+Uri.encode(t.title+" "+t.artist)),true);addButton(bar,"Fonte",()->open(t.source),false);}else if(library.offline(t)||Policy.https(t.url))addButton(bar,"Tocar",()->playTrack(t),true);if(library.offline(t))addButton(bar,"Remover",()->remove(t),false);else if(!t.download.isEmpty())addButton(bar,downloading.contains(t.id)?"Baixando…":"Baixar",()->download(t),true);addButton(bar,library.has("favorites",t.id)?"♥":"♡",()->favorite(t),false);card.addView(bar);if(!t.source.isEmpty()){TextView info=text(discovery?"Informações da faixa ›":"Licença e fonte ›",MUTED,12);info.setPadding(0,dp(4),0,dp(3));info.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Créditos e licença").setMessage(t.artist+"\n"+t.license+"\n\n"+t.source).setPositiveButton("Abrir fonte",(d,i)->open(t.source)).setNegativeButton("Fechar",null).show());card.addView(info);}LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);rows.addView(card,p);}}
    private void search(){
        String q=query.getText().toString().trim();if(q.isEmpty())return;if(q.length()>160){say("Pesquisa muito longa.");return;}
        lastQuery=q;query.clearFocus();root.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(query.getWindowToken(),0);
        lastStatus="Pesquisando no Audius…";status.setText(lastStatus);results=new ArrayList<>();renderRows();
        int ticket=++searchVersion;String client=library.client();boolean only=onlyDownloads;
        searches.execute(()->{
            List<Catalog.Track> found=new ArrayList<>();List<String> errors=new ArrayList<>();
            try{found.addAll(Catalog.audius(q,only));}catch(Exception ex){errors.add("Audius: "+ex.getMessage());}
            List<Catalog.Track> initial=new ArrayList<>(found);
            runOnUiThread(()->{if(closed||ticket!=searchVersion)return;results=initial;lastStatus=initial.size()+" resultado(s) Audius • consultando outras fontes…";if(tab==0){status.setText(lastStatus);renderRows();}});
            if(!client.isEmpty())try{found.addAll(Catalog.jamendo(q,client));}catch(Exception ex){errors.add("Jamendo indisponível");}
            try{found.addAll(Catalog.commons(q));}catch(Exception ex){errors.add("Commons indisponível");}
            if(only)found.removeIf(t->t.download.isEmpty()&&!library.offline(t));
            else if(found.isEmpty()){try{found.addAll(Catalog.itunes(q));}catch(Exception ex){errors.add("iTunes indisponível");}if(found.isEmpty())try{found.addAll(Catalog.musicbrainz(q));}catch(Exception ex){errors.add("MusicBrainz indisponível");}}
            found.sort((a,b)->Boolean.compare(b.download.length()>0||library.offline(b),a.download.length()>0||library.offline(a)));
            int downloadable=0;for(Catalog.Track t:found)if(!t.download.isEmpty())downloadable++;
            String summary=found.size()+" resultado(s) • "+downloadable+" para baixar"+(errors.isEmpty()?"":" • "+String.join(" / ",errors));
            if(found.isEmpty())summary+=". Tente outro artista ou desmarque o filtro.";
            final String label=summary;
            runOnUiThread(()->{if(closed||ticket!=searchVersion)return;results=found;lastStatus=label;if(tab==0){status.setText(lastStatus);renderRows();}});
        });
    }
    private MediaItem item(Catalog.Track t){Uri uri=library.offline(t)?Uri.fromFile(library.file(t)):Uri.parse(t.url);return new MediaItem.Builder().setMediaId(t.id).setUri(uri).setMimeType(t.mime.isEmpty()?null:t.mime).setMediaMetadata(new MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist).build()).build();}
    private void playTrack(Catalog.Track t){if(controller==null){say("Player ainda não conectado.");return;}if(!library.offline(t)&&!Policy.https(t.url)){say("Arquivo offline indisponível.");return;}controller.setMediaItem(item(t));controller.prepare();controller.play();updatePlayer();}
    private void playOffline(){if(controller==null){say("Player ainda não conectado.");return;}List<MediaItem> queue=new ArrayList<>();for(Catalog.Track t:library.list("offline"))if(library.offline(t))queue.add(item(t));if(queue.isEmpty()){say("Nenhuma faixa offline.");return;}controller.setMediaItems(queue);controller.prepare();controller.play();}
    private void updatePlayer(){if(controller==null)return;MediaMetadata m=controller.getMediaMetadata();String title=m.title==null?"Nenhuma faixa em reprodução":m.title.toString();now.setText(title+(m.artist==null?"":"\n"+m.artist));play.setText(controller.isPlaying()?"Pausar":"Reproduzir");long duration=controller.getDuration(),position=Math.max(0,controller.getCurrentPosition());if(duration==C.TIME_UNSET||duration<=0){seek.setEnabled(false);if(!seeking)seek.setProgress(0);clock.setText(time(position)+" / —");}else{seek.setEnabled(controller.isCurrentMediaItemSeekable());if(!seeking)seek.setProgress((int)Math.min(1000,position*1000/duration));clock.setText(time(position)+" / "+time(duration));}}
    private static String time(long ms){long s=ms/1000;return String.format(Locale.ROOT,"%d:%02d",s/60,s%60);}
    private void favorite(Catalog.Track t){try{boolean add=!library.has("favorites",t.id);library.set("favorites",t,add);renderRows();say(add?"Favorito salvo":"Favorito removido");}catch(Exception e){say("Não foi possível salvar favorito.");}}
    private void download(Catalog.Track t){if(downloading.contains(t.id)||library.offline(t)||t.download.isEmpty()||!Policy.https(t.download))return;downloading.add(t.id);renderRows();say("Baixando: "+t.title+". Mantenha o aplicativo aberto.");downloads.execute(()->{File temp=null;HttpURLConnection c=null;String error=null;try{temp=library.temp(t);String link=t.id.startsWith("audius-")?Catalog.verifiedAudiusDownload(t):t.download;c=Catalog.connect(link,t.id.startsWith("commons-"));String ct=c.getContentType();if(ct!=null&&!ct.toLowerCase(Locale.ROOT).startsWith("audio/")&&!ct.toLowerCase(Locale.ROOT).startsWith("application/octet-stream")&&!ct.toLowerCase(Locale.ROOT).startsWith("application/ogg")&&!ct.toLowerCase(Locale.ROOT).startsWith("application/x-flac"))throw new IOException("Resposta não é áudio");if(c.getContentLengthLong()>Catalog.LIMIT)throw new IOException("Arquivo acima de 100 MiB");try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(temp)){Catalog.copy(in,out,Catalog.LIMIT);}library.finish(t,temp);}catch(Exception e){error=e.getMessage()==null?"Erro de download":e.getMessage();}finally{if(c!=null)c.disconnect();if(temp!=null)temp.delete();}String e=error;runOnUiThread(()->{if(closed)return;downloading.remove(t.id);renderRows();say(e==null?"Salvo offline: "+t.title:"Falha: "+e);});});}
    private void remove(Catalog.Track t){new AlertDialog.Builder(this).setTitle("Remover download?").setMessage(t.title+" será excluída da biblioteca offline.").setNegativeButton("Cancelar",null).setPositiveButton("Remover",(d,i)->{try{if(controller!=null&&controller.getCurrentMediaItem()!=null&&t.id.equals(controller.getCurrentMediaItem().mediaId))controller.stop();library.remove(t);renderRows();say("Download removido");}catch(Exception e){say("Falha ao remover");}}).show();}
    private void importAudio(){if(importing)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,8);}catch(Exception e){say("Seletor de arquivos indisponível");}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=8||result!=RESULT_OK||data==null||data.getData()==null||importing)return;Uri uri=data.getData();importing=true;say("Importando áudio…");downloads.execute(()->{File temp=null;String error=null;try{String id="local-"+UUID.randomUUID();String name="Áudio importado",mime=getContentResolver().getType(uri);try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}Catalog.Track draft=new Catalog.Track(id,name,"Arquivo local","","","Arquivo próprio","",mime==null?"":mime);temp=library.temp(draft);try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){if(in==null)throw new IOException("Arquivo indisponível");Catalog.copy(in,out,Catalog.LIMIT);}String artist="Arquivo local",title=name;MediaMetadataRetriever retriever=new MediaMetadataRetriever();try{retriever.setDataSource(temp.getAbsolutePath());String a=retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),n=retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);if(a!=null&&!a.isEmpty())artist=a;if(n!=null&&!n.isEmpty())title=n;}catch(Exception ignored){}finally{try{retriever.release();}catch(Exception ignored){}}library.finish(new Catalog.Track(id,title,artist,"","","Arquivo próprio","",draft.mime),temp);}catch(Exception e){error=e.getMessage();if(error==null)error="Importação falhou";}finally{if(temp!=null)temp.delete();}String e=error;runOnUiThread(()->{if(closed)return;importing=false;renderRows();say(e==null?"Áudio importado":"Falha: "+e);});});}
    private void settings(){EditText key=new EditText(this);key.setSingleLine(true);key.setHint("Client ID opcional do Jamendo");key.setText(library.client());new AlertDialog.Builder(this).setTitle("Catálogos de música").setMessage("Audius é o catálogo principal: pesquisa, streaming e download de faixas liberadas pelo artista. Não exige chave para consultas públicas, sujeito aos limites da API. Commons oferece arquivos autorizados. Jamendo é opcional. YouTube abre a pesquisa externa.").setView(key).setNeutralButton("Obter Client ID",(d,i)->open("https://developer.jamendo.com/" )).setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,i)->{library.client(key.getText().toString().trim());say("Ajustes salvos");}).show();}
    private void open(String url){if(!Policy.https(url))return;try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){say("Nenhum navegador disponível");}}
    private void say(String s){if(!closed)Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onStart(){super.onStart();visible=true;handler.removeCallbacks(ticker);handler.post(ticker);}
    @Override protected void onStop(){visible=false;handler.removeCallbacks(ticker);super.onStop();}
    @Override protected void onDestroy(){closed=true;visible=false;handler.removeCallbacksAndMessages(null);searches.shutdownNow();downloads.shutdownNow();if(connection!=null)MediaController.releaseFuture(connection);super.onDestroy();}
}
