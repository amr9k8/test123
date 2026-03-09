package com.manageengine.ads.fw.ssl;

import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.X509TrustManager;

public class ADSTrustManager implements X509TrustManager {
   private static Logger out = Logger.getLogger("ADSLogger");
   private final X509TrustManager tm;
   public X509Certificate[] chain;

   public ADSTrustManager(X509TrustManager tm) {
      this.tm = tm;
   }

   @Override
   public X509Certificate[] getAcceptedIssuers() {
      return null;
   }

   @Override
   public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
   }

   @Override
   public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
      try {
         this.chain = chain;
         this.tm.checkServerTrusted(chain, authType);
      } catch (CertificateException var4) {
         out.log(Level.INFO, "Error in Server certificate : " + var4.getMessage());
      }
   }
}
