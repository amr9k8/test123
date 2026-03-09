package com.adventnet.rss.reader;

import com.adventnet.rss.impl.IdGenerator;

public class FeedProxyParams {
   private long proxyId = IdGenerator.getInstance().getId();
   private String proxyUserName;
   private String proxyPassword;
   private String proxyHost;
   private int proxyPort;

   public long getProxyId() {
      return this.proxyId;
   }

   public void setProxyId(long proxyId) {
      this.proxyId = proxyId;
   }

   public void setProxyHost(String proxyHost) {
      this.proxyHost = proxyHost;
   }

   public void setProxyPort(int proxyPort) {
      this.proxyPort = proxyPort;
   }

   public String getProxyHost() {
      return this.proxyHost;
   }

   public int getProxyPort() {
      return this.proxyPort;
   }

   public void setProxyUserName(String proxyUserName) {
      this.proxyUserName = proxyUserName;
   }

   public String getProxyUserName() {
      return this.proxyUserName;
   }

   public void setProxyPassword(String proxyPassword) {
      this.proxyPassword = proxyPassword;
   }

   public String getProxyPassword() {
      return this.proxyPassword;
   }
}
