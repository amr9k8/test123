package com.manageengine.ads.fw.util.module;

public interface ModuleChangeListener {
   void preUpdate(String var1, Object var2) throws Exception;

   void postUpdate(String var1, Object var2) throws Exception;
}
