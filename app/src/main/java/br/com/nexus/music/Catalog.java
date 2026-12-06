package br.com.nexus.music;

import android.text.Html;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Catalog {
    static final long LIMIT=100L*1024*1024;
    static final class Track {
        final String id,title,artist,url,download,license,source,mime;
        Track(String id,String title,String artist,String url,String download,String license,String source,String mime){this.id=id;this.title=title;this.artist=artist;this.url=url;this.download=download;this.license=license;this.source=source;this.mime=mime;}
        JSONObject json() throws JSONException {return new JSONObject().put("id",id).put("title",title).put("artist",artist).put("url",url).put("download",download).put("license",license).put("source",source).put("mime",mime);}
        static Track read(JSONObject j){return new Track(j.optString("id"),j.optString("title"),j.optString("artist"),j.optString("url"),j.optString("download"),j.optString("license"),j.optString("source"),j.optString("mime"));}
    }
    private static String enc(String v) throws Exception{return URLEncoder.encode(v,"UTF-8");}
    static HttpURLConnection connect(String url,boolean commons) throws Exception {
        for(int i=0;i<6;i++){
            if(!Policy.https(url) || (commons&&!Policy.commonsAudio(url)))throw new IOException("Endereço de download não autorizado");
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","NexusMusic/1.0.2 (https://github.com/mundocraft1313lpp-ai/Nexus-Music)");
            int status=c.getResponseCode();
            if(status>=300&&status<400){String loc=c.getHeaderField("Location");c.disconnect();if(loc==null)throw new IOException("Redirecionamento inválido");url=new URL(new URL(url),loc).toString();continue;}
            if(status!=200){c.disconnect();throw new IOException("Servidor HTTP "+status);}return c;
        }throw new IOException("Redirecionamentos demais");
    }
    private static JSONObject json(String url) throws Exception {HttpURLConnection c=connect(url,false);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){copy(in,out,4L*1024*1024);return new JSONObject(out.toString("UTF-8"));}finally{c.disconnect();}}
    static void copy(InputStream in,OutputStream out,long limit) throws IOException {byte[] buf=new byte[16384];long total=0;int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");total+=n;if(total>limit)throw new IOException("Arquivo excede o limite");out.write(buf,0,n);}if(total==0)throw new IOException("Arquivo vazio");}
    private static String meta(JSONObject m,String key){JSONObject v=m==null?null:m.optJSONObject(key);return v==null?"":Html.fromHtml(v.optString("value"),Html.FROM_HTML_MODE_LEGACY).toString().trim();}
    static List<Track> commons(String query) throws Exception {
        String api="https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrnamespace=6&gsrlimit=30&gsrsearch="+enc(query+" filetype:audio")+"&prop=imageinfo&iiprop=url%7Cmime%7Csize%7Cextmetadata&iiextmetadatafilter=LicenseShortName%7CLicenseUrl%7CArtist%7CCredit%7CAttribution";
        JSONObject j=json(api);if(j.has("error"))throw new IOException("Erro na busca Commons");ArrayList<Track> out=new ArrayList<>();JSONObject q=j.optJSONObject("query");JSONArray pages=q==null?null:q.optJSONArray("pages");if(pages==null)return out;
        for(int i=0;i<pages.length();i++){JSONObject p=pages.getJSONObject(i);JSONArray infos=p.optJSONArray("imageinfo");if(infos==null||infos.length()==0)continue;JSONObject info=infos.getJSONObject(0);String url=info.optString("url"),mime=info.optString("mime");JSONObject m=info.optJSONObject("extmetadata");String lic=meta(m,"LicenseShortName"),licUrl=meta(m,"LicenseUrl");if(!Policy.commonsAudio(url)||!mime.startsWith("audio/")||!Policy.commonsLicense(lic))continue;
            String artist=meta(m,"Artist");String attribution=meta(m,"Attribution");if(!attribution.isEmpty())artist=attribution;String credit=meta(m,"Credit");if(!credit.isEmpty()&&!credit.equals(artist))artist+=(artist.isEmpty()?"":" • ")+credit;if(artist.isEmpty())artist="Ver autor na fonte";
            String title=p.optString("title").replaceFirst("^File:","").replaceFirst("(?i)\\.(ogg|oga|opus|mp3|wav|flac|mid|midi)$","");String source=info.optString("descriptionurl");if(!Policy.https(source))continue;
            out.add(new Track("commons-"+p.optLong("pageid"),title,artist,url,info.optLong("size",LIMIT+1)<=LIMIT?url:"",lic+(licUrl.isEmpty()?"":" • "+licUrl),source,mime));
        }return out;
    }
    static List<Track> jamendo(String query,String client) throws Exception {
        JSONObject j=json("https://api.jamendo.com/v3.0/tracks/?format=json&limit=30&audioformat=mp32&audiodlformat=mp32&client_id="+enc(client)+"&search="+enc(query));JSONObject header=j.optJSONObject("headers");if(header==null||!"success".equals(header.optString("status")))throw new IOException("Jamendo recusou a busca. Confira o Client ID.");ArrayList<Track> out=new ArrayList<>();JSONArray tracks=j.optJSONArray("results");if(tracks==null)return out;
        for(int i=0;i<tracks.length();i++){JSONObject t=tracks.getJSONObject(i);String url=t.optString("audio"),dl=t.optString("audiodownload"),lic=t.optString("license_ccurl"),source=t.optString("shareurl");if(!Policy.https(url)||!Policy.https(source))continue;boolean allowed=Policy.jamendoDownload(t.optBoolean("audiodownload_allowed",false),dl,lic);out.add(new Track("jamendo-"+t.optString("id"),t.optString("name"),t.optString("artist_name"),url,allowed?dl:"",lic,source,"audio/mpeg"));}return out;
    }

    // Metadata discovery only: no preview/audio URL is collected from either provider.
    static List<Track> itunes(String query) throws Exception {
        JSONObject j=json("https://itunes.apple.com/search?country=BR&media=music&entity=song&limit=40&term="+enc(query));
        JSONArray a=j.optJSONArray("results"); ArrayList<Track> out=new ArrayList<>();
        if(a==null)throw new IOException("Resposta iTunes inválida");
        for(int i=0;i<a.length();i++){
            JSONObject t=a.optJSONObject(i); if(t==null)continue;
            String id=t.optString("trackId"), title=t.optString("trackName"),artist=t.optString("artistName"),source=t.optString("trackViewUrl");
            if(id.isEmpty()||title.isEmpty()||artist.isEmpty()||!Policy.https(source))continue;
            out.add(new Track("itunes-"+id,title,artist,"","","Somente descoberta • consulte a fonte oficial",source,""));
        } return out;
    }
    private static long lastMb=0;
    static synchronized List<Track> musicbrainz(String query) throws Exception {
        long wait=1100-(android.os.SystemClock.elapsedRealtime()-lastMb);
        if(lastMb!=0&&wait>0)Thread.sleep(wait);
        lastMb=android.os.SystemClock.elapsedRealtime();
        JSONObject j=json("https://musicbrainz.org/ws/2/recording/?fmt=json&limit=30&query="+enc(query));
        JSONArray a=j.optJSONArray("recordings"); ArrayList<Track> out=new ArrayList<>();
        if(a==null)throw new IOException("Resposta MusicBrainz inválida");
        Set<String> seen=new HashSet<>();
        for(int i=0;i<a.length();i++){
            JSONObject t=a.optJSONObject(i); if(t==null)continue;
            String id=t.optString("id"), title=t.optString("title");
            if(!id.matches("[a-fA-F0-9-]{36}")||title.isEmpty())continue;
            JSONArray ac=t.optJSONArray("artist-credit"); StringBuilder artist=new StringBuilder();
            if(ac!=null)for(int k=0;k<ac.length();k++){JSONObject c=ac.optJSONObject(k);if(c!=null){JSONObject ar=c.optJSONObject("artist");artist.append(c.optString("name",ar==null?"":ar.optString("name"))).append(c.optString("joinphrase"));}}
            String name=artist.toString().trim(); if(name.isEmpty())name="Artista não informado";
            if(!seen.add((title+"|"+name).toLowerCase(Locale.ROOT)))continue;
            out.add(new Track("mb-"+id,title,name,"","","Somente descoberta • metadados MusicBrainz","https://musicbrainz.org/recording/"+id,""));
        } return out;
    }

    private static final String AUDIUS="https://api.audius.co/v1";
    private static boolean gated(JSONObject t,String field){Object v=t.opt(field);if(v==null||v==JSONObject.NULL)return false;if(v instanceof JSONObject)return ((JSONObject)v).length()!=0;return true;}
    private static boolean audiusAllowed(JSONObject t){
        return Policy.audiusDownload(t.optBoolean("is_downloadable",t.optBoolean("downloadable",false)),gated(t,"download_conditions"),t.optBoolean("is_download_gated",false),t.optBoolean("is_unlisted",false));
    }
    private static String audiusEndpoint(String id,String action){return AUDIUS+"/tracks/"+id+"/"+action+"?app_name=NexusMusic";}
    static List<Track> audius(String query,boolean onlyDownloadable) throws Exception {
        JSONObject response=json(AUDIUS+"/tracks/search?app_name=NexusMusic&limit=40&query="+enc(query)+(onlyDownloadable?"&only_downloadable=true":""));
        JSONArray a=response.optJSONArray("data");if(a==null)throw new IOException("Resposta Audius inválida");
        ArrayList<Track> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(int i=0;i<a.length();i++){
            JSONObject t=a.optJSONObject(i);if(t==null)continue;
            String id=t.optString("id"),title=t.optString("title");if(!Policy.audiusId(id)||title.isEmpty()||!seen.add(id)||t.optBoolean("is_unlisted",false))continue;
            boolean dl=audiusAllowed(t);
            boolean stream=t.optBoolean("is_streamable",true)&&!t.optBoolean("is_stream_gated",false)&&!gated(t,"stream_conditions");
            if(onlyDownloadable&&!dl)continue;
            if(!dl&&!stream)continue;
            JSONObject u=t.optJSONObject("user");String artist=u==null?"Artista Audius":u.optString("name","Artista Audius");
            String permalink=t.optString("permalink"),source=permalink.startsWith("/")&&!permalink.startsWith("//")?"https://audius.co"+permalink:"https://audius.co";
            out.add(new Track("audius-"+id,title,artist,stream?audiusEndpoint(id,"stream"):"",dl?audiusEndpoint(id,"download"):"",dl?"Download liberado na API Audius; uso pessoal conforme direitos do artista":"Streaming Audius",source,""));
        }
        return out;
    }
    static String verifiedAudiusDownload(Track track) throws Exception {
        String id=track.id.substring("audius-".length());if(!Policy.audiusId(id))throw new IOException("Faixa inválida");
        JSONObject t=json(AUDIUS+"/tracks/"+id+"?app_name=NexusMusic").optJSONObject("data");
        if(t==null||!id.equals(t.optString("id"))||!audiusAllowed(t))throw new IOException("O artista não disponibiliza mais download livre desta faixa.");
        return audiusEndpoint(id,"download");
    }
}
