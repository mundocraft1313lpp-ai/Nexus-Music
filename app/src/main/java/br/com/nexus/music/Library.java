package br.com.nexus.music;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.*;
import java.util.*;

final class Library {
    private final SharedPreferences prefs;
    private final File dir;
    Library(Context c){prefs=c.getSharedPreferences("music",Context.MODE_PRIVATE);dir=new File(c.getFilesDir(),"offline");dir.mkdirs();}
    synchronized List<Catalog.Track> list(String key){ArrayList<Catalog.Track> out=new ArrayList<>();try{JSONArray a=new JSONArray(prefs.getString(key,"[]"));for(int i=0;i<a.length();i++)out.add(Catalog.Track.read(a.getJSONObject(i)));}catch(Exception ignored){}return out;}
    synchronized boolean has(String key,String id){for(Catalog.Track t:list(key))if(t.id.equals(id))return true;return false;}
    synchronized void set(String key,Catalog.Track t,boolean add)throws Exception{List<Catalog.Track> list=list(key);list.removeIf(x->x.id.equals(t.id));if(add)list.add(0,t);JSONArray a=new JSONArray();for(Catalog.Track x:list)a.put(x.json());if(!prefs.edit().putString(key,a.toString()).commit())throw new IOException("Não foi possível salvar a biblioteca");}
    File file(Catalog.Track t){return new File(dir,t.id.replaceAll("[^a-zA-Z0-9_-]","_")+".audio");}
    File temp(Catalog.Track t)throws IOException{return File.createTempFile("nexus-",".part",dir);}
    boolean offline(Catalog.Track t){return has("offline",t.id)&&file(t).isFile();}
    synchronized void finish(Catalog.Track t,File temp)throws Exception{File dest=file(t);if(!temp.renameTo(dest))throw new IOException("Não foi possível salvar o arquivo");try{set("offline",t,true);}catch(Exception e){dest.delete();throw e;}}
    synchronized void remove(Catalog.Track t)throws Exception{set("offline",t,false);File f=file(t);if(f.exists()&&!f.delete())throw new IOException("Não foi possível remover o arquivo");}
    String client(){return prefs.getString("jamendo","");}
    void client(String value){prefs.edit().putString("jamendo",value).apply();}
}
