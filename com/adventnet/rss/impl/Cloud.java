package com.adventnet.rss.impl;

import com.adventnet.rss.core.CloudIF;
import java.io.Serializable;

public class Cloud implements CloudIF, Serializable {
   private long id = IdGenerator.getInstance().getId();
   private String domain;
   private int port;
   private String path;
   private String registerProcedure;
   private String protocol;

   public Cloud() {
      this("[No Cloud]", -1, null, null, null);
   }

   public Cloud(String domain, int port, String path, String registerProcedure, String protocol) {
      this.domain = domain;
      this.port = port;
      this.path = path;
      this.registerProcedure = registerProcedure;
      this.protocol = protocol;
   }

   public long getId() {
      return this.id;
   }

   public void setId(long id) {
      this.id = id;
   }

   public String getDomain() {
      return this.domain;
   }

   public void setDomain(String domain) {
      this.domain = domain;
   }

   public int getPort() {
      return this.port;
   }

   public void setPort(int port) {
      this.port = port;
   }

   public String getPath() {
      return this.path;
   }

   public void setPath(String path) {
      this.path = path;
   }

   public String getRegisterProcedure() {
      return this.registerProcedure;
   }

   public void setRegisterProcedure(String registerProcedure) {
      this.registerProcedure = registerProcedure;
   }

   public String getProtocol() {
      return this.protocol;
   }

   public void setProtocol(String protocol) {
      this.protocol = protocol;
   }
}
