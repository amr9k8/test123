package com.adventnet.persistence;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import java.util.List;

public interface ReadOnlyPersistence {
   DataObject get(String var1, Row var2) throws DataAccessException;

   DataObject get(String var1, List var2) throws DataAccessException;

   DataObject get(String var1, Criteria var2) throws DataAccessException;

   DataObject get(List var1, Criteria var2) throws DataAccessException;

   DataObject get(List var1, List var2) throws DataAccessException;

   DataObject get(List var1, Row var2) throws DataAccessException;

   DataObject get(List var1, List var2, Criteria var3) throws DataAccessException;

   DataObject get(SelectQuery var1) throws DataAccessException;

   DataObject get(SelectQuery var1, Object[] var2) throws DataAccessException;

   DataObject getForPersonalities(List var1, Criteria var2) throws DataAccessException;

   DataObject getForPersonalities(List var1, List var2) throws DataAccessException;

   DataObject getForPersonalities(List var1, Row var2) throws DataAccessException;

   DataObject getForPersonalities(List var1, List var2, Row var3) throws DataAccessException;

   DataObject getForPersonalities(List var1, List var2, List var3) throws DataAccessException;

   DataObject getForPersonalities(List var1, List var2, Criteria var3) throws DataAccessException;

   DataObject getForPersonality(String var1, Criteria var2) throws DataAccessException;

   DataObject getForPersonality(String var1, List var2) throws DataAccessException;

   DataObject getForPersonality(String var1, Row var2) throws DataAccessException;

   List getPersonalities(Row var1) throws DataAccessException;

   DataObject getCompleteData(Row var1) throws DataAccessException;

   DataObject getPrimaryKeys(String var1, Criteria var2) throws DataAccessException;

   boolean isInstanceOf(Row var1, List var2) throws DataAccessException;

   boolean isInstanceOf(Row var1, String var2) throws DataAccessException;

   List getDominantPersonalities(Row var1) throws DataAccessException;
}
