package com.zoho.waf.api.ma.client.clamav;

import java.io.Serializable;

public class CLAMAVConfiguration implements Serializable {
   private String host = null;
   private int port = 0;
   private boolean isClamAVInstrumentationEnabled = true;
   private int readTimeOut = 60000;
   private int connectionTimeOut = 60000;

   public CLAMAVConfiguration(String host, int port) {
      this.host = host;
      this.port = port;
   }

   public void setClamAVInstrumentation(boolean isClamAVInstrumentationEnabled) {
      this.isClamAVInstrumentationEnabled = isClamAVInstrumentationEnabled;
   }

   public void setReadTimeOut(int readTimeOut) {
      this.readTimeOut = readTimeOut;
   }

   public void setConnectionTimeOut(int connectionTimeOut) {
      this.connectionTimeOut = connectionTimeOut;
   }

   public String getHost() {
      return this.host;
   }

   public int getPort() {
      return this.port;
   }

   public boolean isClamAVInstrumentationEnabled() {
      return this.isClamAVInstrumentationEnabled;
   }

   public int getReadTimeOut() {
      return this.readTimeOut;
   }

   public int getConnectionTimeOut() {
      return this.connectionTimeOut;
   }
}
