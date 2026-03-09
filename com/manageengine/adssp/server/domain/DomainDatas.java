package com.manageengine.adssp.server.domain;

import java.util.Hashtable;

public class DomainDatas {
   private static volatile DomainDatas instance = null;
   private Hashtable hash = null;

   public static DomainDatas getInstance() {
      if (instance == null) {
         synchronized (DomainDatas.class) {
            if (instance == null) {
               instance = new DomainDatas();
            }
         }
      }

      return instance;
   }

   public DomainDatas() {
      this.hash = new Hashtable();
   }

   public void setValue(String domainName, String key, Object value) {
      Hashtable values = (Hashtable)this.hash.get(domainName);
      if (values == null) {
         values = new Hashtable();
         this.hash.put(domainName, values);
      }

      values.put(key, value);
   }

   public Object getValue(String domainName, String key) {
      Hashtable values = (Hashtable)this.hash.get(domainName);
      return values == null ? null : values.get(key);
   }
}
