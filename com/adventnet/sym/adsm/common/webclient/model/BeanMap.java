package com.adventnet.sym.adsm.common.webclient.model;

import java.util.HashMap;

public class BeanMap extends HashMap {
   public String getProperty(Object key) {
      Object ret = super.get(key);
      if (ret == null) {
         ret = "";
      }

      return ret.toString();
   }
}
