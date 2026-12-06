package br.com.nexus.music;
public final class PolicyTest {
  static int n=0; static void check(boolean b){n++; if(!b)throw new AssertionError("test "+n);}
  public static void main(String[] args){
    check(Policy.commonsAudio("https://upload.wikimedia.org/a.ogg"));
    check(!Policy.commonsAudio("https://upload.wikimedia.org.evil.test/a.ogg"));
    check(!Policy.commonsAudio("http://upload.wikimedia.org/a.ogg"));
    check(!Policy.https("https://example.org@evil.test/a"));
    check(Policy.commonsLicense("CC BY-SA 4.0"));
    check(Policy.commonsLicense("Public domain"));
    check(Policy.commonsLicense("CC0"));
    check(!Policy.commonsLicense("Unknown"));
    check(!Policy.commonsLicense("All rights reserved"));
    check(Policy.jamendoDownload(true,"https://example.org/a.mp3","https://creativecommons.org/licenses/by/4.0/"));
    check(!Policy.jamendoDownload(false,"https://example.org/a.mp3","https://creativecommons.org/licenses/by/4.0/"));
    check(!Policy.jamendoDownload(true,"https://example.org/a.mp3",""));
    check(Policy.audiusId("D7KyD"));
    check(!Policy.audiusId("../download"));
    check(Policy.audiusDownload(true,false,false,false));
    check(!Policy.audiusDownload(false,false,false,false));
    check(!Policy.audiusDownload(true,true,false,false));
    check(!Policy.audiusDownload(true,false,true,false));
    check(!Policy.audiusDownload(true,false,false,true));
    System.out.println(n+" testes aprovados");
  }
}
