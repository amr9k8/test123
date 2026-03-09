package com.adventnet.persistence.personality.internal;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public interface PCInfo extends Cloneable {
   List<String> getConstituentTables(String var1) throws DataAccessException;

   List<String> getConstituentTables(List<String> var1) throws DataAccessException;

   List<String> getContainedPersonalities(String var1) throws DataAccessException;

   List<String> getPersonalities(List<String> var1) throws DataAccessException;

   List<String> getDominantPersonalities(List<String> var1) throws DataAccessException;

   String getDominantTableForPersonality(String var1) throws DataAccessException;

   DataObject initializePersonalityConfiguration(String var1, URL var2) throws DataAccessException;

   void addPersonalities(String var1, DataObject var2) throws DataAccessException;

   List<String> getPersonalityNames(String var1) throws DataAccessException;

   boolean removePersonality(String var1) throws DataAccessException;

   boolean removePersonality(String var1, boolean var2) throws DataAccessException;

   void removePersonalityConfiguration(String var1) throws DataAccessException;

   void removePersonalityConfiguration(String var1, boolean var2) throws DataAccessException;

   boolean isIndexed(String var1) throws DataAccessException;

   LinkedHashMap getSelectQueryTemplates(String var1) throws DataAccessException;

   boolean isPartOfPersonality(String var1) throws DataAccessException;

   SelectQuery getSelectQuery(String var1) throws DataAccessException;

   String getDominantTable(String var1) throws DataAccessException;

   boolean isFKPartOfPersonality(String var1) throws DataAccessException;

   boolean isPartOfIndexedPersonality(String var1) throws DataAccessException;

   List<String> getMandatoryConstituentTables(String var1) throws DataAccessException;

   Map<String, String> getFKsForConstituentTables(String var1) throws DataAccessException;

   List<String> getAllPersonalities(String var1) throws DataAccessException;

   @Override
   Object clone();
}
