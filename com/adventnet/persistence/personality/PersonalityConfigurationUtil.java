package com.adventnet.persistence.personality;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.personality.internal.PCInfo;
import com.zoho.conf.Configuration;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PersonalityConfigurationUtil {
   private static PCInfo pcInfo = null;
   private static String pcInfoClass = Configuration.getString("PCInfo", "com.adventnet.persistence.personality.internal.LocalPCInfo");

   private PersonalityConfigurationUtil() {
   }

   public static List<String> getConstituentTables(String personalityName) throws DataAccessException {
      return pcInfo.getConstituentTables(personalityName);
   }

   public static List<String> getConstituentTables(List<String> personalityNames) throws DataAccessException {
      return pcInfo.getConstituentTables(personalityNames);
   }

   public static List<String> getContainedPersonalities(String tableName) throws DataAccessException {
      return pcInfo.getContainedPersonalities(tableName);
   }

   public static List<String> getPersonalities(List<String> tableNames) throws DataAccessException {
      return pcInfo.getPersonalities(tableNames);
   }

   public static List<String> getDominantPersonalities(List<String> tableNames) throws DataAccessException {
      return pcInfo.getDominantPersonalities(tableNames);
   }

   public static String getDominantTableForPersonality(String personalityName) throws DataAccessException {
      return pcInfo.getDominantTableForPersonality(personalityName);
   }

   public static DataObject initializePersonalityConfiguration(String moduleName, URL url) throws DataAccessException {
      DataObject dataObject = null;
      synchronized (pcInfo) {
         PCInfo newPCInfo = (PCInfo)pcInfo.clone();
         dataObject = newPCInfo.initializePersonalityConfiguration(moduleName, url);
         pcInfo = newPCInfo;
         return dataObject;
      }
   }

   public static void addPersonalities(String moduleName, DataObject personalityDO) throws DataAccessException {
      PCInfo newPCInfo = (PCInfo)pcInfo.clone();
      newPCInfo.addPersonalities(moduleName, personalityDO);
      pcInfo = newPCInfo;
   }

   public static boolean removePersonality(String personalityName, boolean deleteFromDB) throws DataAccessException {
      PCInfo newPCInfo = (PCInfo)pcInfo.clone();
      boolean result = newPCInfo.removePersonality(personalityName, deleteFromDB);
      pcInfo = newPCInfo;
      return result;
   }

   public static void removePersonalityConfiguration(String moduleName) throws DataAccessException {
      removePersonalityConfiguration(moduleName, true);
   }

   public static void removePersonalityConfiguration(String moduleName, boolean deleteFromDB) throws DataAccessException {
      PCInfo newPCInfo = (PCInfo)pcInfo.clone();
      newPCInfo.removePersonalityConfiguration(moduleName, deleteFromDB);
      pcInfo = newPCInfo;
   }

   public static boolean isIndexed(String tableName) throws DataAccessException {
      return pcInfo.isIndexed(tableName);
   }

   public static List<String> getPersonalityNames(String moduleName) throws DataAccessException {
      return pcInfo.getPersonalityNames(moduleName);
   }

   public static LinkedHashMap getSelectQueryTemplates(String moduleName) throws DataAccessException {
      return pcInfo.getSelectQueryTemplates(moduleName);
   }

   public static boolean isPartOfPersonality(String tableName) throws DataAccessException {
      return pcInfo.isPartOfPersonality(tableName);
   }

   public static boolean areAllPersonalitiesNotIndexed(List<String> deepRetrievedPersonalities) throws DataAccessException {
      if (deepRetrievedPersonalities != null) {
         for (int i = 0; i < deepRetrievedPersonalities.size(); i++) {
            String persName = deepRetrievedPersonalities.get(i);
            if (persName != null) {
               String dominantTable = getDominantTableForPersonality(persName);
               if (isIndexed(dominantTable)) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   /** @deprecated */
   public static SelectQuery getSelectQuery(String personalityName) throws DataAccessException {
      return pcInfo.getSelectQuery(personalityName);
   }

   public static String getDominantTable(String tableName) throws DataAccessException {
      return pcInfo.getDominantTable(tableName);
   }

   public static boolean isFKPartOfPersonality(String foreignKeyName) throws DataAccessException {
      return pcInfo.isFKPartOfPersonality(foreignKeyName);
   }

   public static List<String> getMandatoryConstituentTables(String personalityName) throws DataAccessException {
      return pcInfo.getMandatoryConstituentTables(personalityName);
   }

   public static Map<String, String> getFKsForConstituentTables(String personalityName) throws DataAccessException {
      return pcInfo.getFKsForConstituentTables(personalityName);
   }

   public static boolean isPartOfIndexedPersonality(String tableName) throws DataAccessException {
      return pcInfo.isPartOfIndexedPersonality(tableName);
   }

   public static void unloadAllPersonalities() {
      pcInfo = getNewPCInfoInstance();
   }

   private static PCInfo getNewPCInfoInstance() {
      try {
         pcInfo = (PCInfo)Class.forName(pcInfoClass).newInstance();
         return pcInfo;
      } catch (Exception var1) {
         throw new IllegalArgumentException("Exception occurred while instantiating the PCInfo class", var1);
      }
   }

   static {
      try {
         pcInfo = (PCInfo)Class.forName(pcInfoClass).newInstance();
      } catch (Exception var1) {
         throw new IllegalArgumentException("Exception occurred while instantiating the PCInfo class", var1);
      }
   }
}
