package com.adventnet.db.migration.handler;

import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.tree.ConfTree;
import com.zoho.conf.tree.ConfTreeBuilder;
import java.io.File;
import java.util.Locale;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class NonMickeyTableHandlerUtil {
   private static final Logger LOGGER = Logger.getLogger(DefaultNonMickeyTablesHandler.class.getName());
   private static ConfTree confTree;
   private static String confFilePath = AppResources.SERVER_HOME + File.separator + "conf" + File.separator + "sql.conf";

   public static String getSQLForCreate(String tableName, String dbName) {
      return getSQLFor(confTree, "create", tableName, dbName);
   }

   public static String getSQLForSelect(String tableName, String dbName) {
      return getSQLFor(confTree, "select", tableName, dbName);
   }

   public static String getSQLForInsert(String tableName, String dbName) {
      return getSQLFor(confTree, "insert", tableName, dbName);
   }

   public static String getSQLForUpdate(String tableName, String dbName) {
      return getSQLFor(confTree, "update", tableName, dbName);
   }

   public static String getSQLForIndexKey(String tableName, String dbName) {
      return getSQLFor(confTree, "create.indexkey", tableName, dbName);
   }

   public static String getSQLForUniqueKey(String tableName, String dbName) {
      return getSQLFor(confTree, "create.uniquekey", tableName, dbName);
   }

   public static String getSQLForPrimaryKey(String tableName, String dbName) {
      return getSQLFor(confTree, "create.primarykey", tableName, dbName);
   }

   public static String getSQLForForeignKey(String tableName, String dbName) {
      return getSQLFor(confTree, "create.foreignkey", tableName, dbName);
   }

   public static String getSQLFor(ConfTree confTree, String keyPattern, String tableName, String dbName) {
      if (confTree == null) {
         return null;
      } else {
         String retString = null;
         if (dbName != null) {
            ConfTree subTree = confTree.getSubTree(dbName.toLowerCase(Locale.ENGLISH) + "." + keyPattern, true);
            retString = getMatchedStatement(subTree, tableName);
            if (retString == null) {
               subTree = confTree.getSubTree(keyPattern, true);
               retString = getMatchedStatement(subTree, tableName);
            }
         } else {
            ConfTree subTree = confTree.getSubTree(keyPattern, true);
            retString = getMatchedStatement(subTree, tableName);
         }

         if (retString != null) {
            retString = retString.replaceAll("@tablename@", tableName);
         }

         return retString;
      }
   }

   private static String getMatchedStatement(ConfTree subTree, String tableName) {
      String retString = null;
      String key = null;
      if (subTree == null) {
         return null;
      } else {
         for (String var6 : subTree.keySet()) {
            Pattern pattern = Pattern.compile(var6, 2);
            LOGGER.fine(var6 + " isEquals " + tableName);
            if (pattern.matcher(tableName).matches()) {
               retString = subTree.get(var6);
               break;
            }
         }

         return retString;
      }
   }

   static {
      try {
         File sqlConf = new File(confFilePath);
         if (!sqlConf.exists()) {
            LOGGER.info("sql.conf file not found...");
         } else {
            confTree = ((ConfTreeBuilder)ConfTreeBuilder.confTree().fromConfFile(confFilePath)).build();
            LOGGER.info("sql.conf file is initialized");
         }
      } catch (Exception var1) {
         LOGGER.severe("Exception occurred while parsing sql.conf" + var1.getMessage());
         var1.printStackTrace();
      }
   }
}
