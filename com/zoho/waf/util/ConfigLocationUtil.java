package com.zoho.waf.util;

import java.io.File;

public class ConfigLocationUtil {
   private static final String CONF = "conf";
   private static final String WAF_CONFIG = "waf";
   private static final String RESOURCES = "resources";
   private static final String RULE_ENGINE = "ruleengine";
   private static final String PORTAL = "portal";

   public static File getWebAppDir() {
      String resourceName = WAFCommonUtil.class.getName().replaceAll("\\.", "/") + ".class";
      String classLoaderPath = Thread.currentThread().getContextClassLoader().getResource(resourceName).getPath();
      int jarPathIndex = classLoaderPath.indexOf("!");
      if (jarPathIndex != -1) {
         classLoaderPath = classLoaderPath.substring(5, jarPathIndex);
      }

      String libPath = classLoaderPath.substring(0, classLoaderPath.lastIndexOf("/"));
      int libPathIndex = libPath.lastIndexOf("/lib");
      if (libPathIndex != -1) {
         String serverHomePath = libPath.substring(0, libPathIndex);
         return new File(serverHomePath);
      } else {
         return new File(libPath);
      }
   }

   public static File getDefaultWAFConfigurationDir() {
      File libDir = getWebAppDir();
      return libDir != null ? new File(libDir, "waf") : null;
   }

   public static File getAppConfDir() {
      File libDir = getWebAppDir();
      return libDir != null ? new File(libDir, "conf") : null;
   }

   public static File getDefaultWAFPropertiesFile() {
      File confDir = getAppConfDir();
      return confDir != null ? new File(confDir, "waf.properties") : null;
   }

   public static File getAgentResourcesDir() {
      File libDir = getWebAppDir();
      return libDir != null ? new File(libDir, "resources") : null;
   }

   public static File getRuleEngineResourceDir() {
      File resourcesDir = getAgentResourcesDir();
      return resourcesDir != null ? new File(getAgentResourcesDir(), "ruleengine") : null;
   }

   public static File getPortalResourceDir() {
      File resourcesDir = getAgentResourcesDir();
      return resourcesDir != null ? new File(getAgentResourcesDir(), "portal") : null;
   }
}
