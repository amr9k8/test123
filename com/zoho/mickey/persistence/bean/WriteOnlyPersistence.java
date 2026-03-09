package com.zoho.mickey.persistence.bean;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;

public interface WriteOnlyPersistence {
   void add(InsertQueryImpl var1) throws DataAccessException;

   DataObject update(DataObject var1) throws DataAccessException;

   int update(UpdateQuery var1) throws DataAccessException;

   int delete(DeleteQuery var1) throws DataAccessException;

   DataObject add(DataObject var1) throws DataAccessException;

   DataObject constructDataObject() throws DataAccessException;

   void delete(Criteria var1) throws DataAccessException;

   void delete(Row var1) throws DataAccessException;

   DataObject fillGeneratedValues(DataObject var1) throws DataAccessException;
}
