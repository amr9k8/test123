package com.adventnet.persistence;

import java.util.List;

public interface OperationHandler {
   void addRow(int var1, Row var2) throws DataAccessException;

   void addRow(int var1, Row var2, int var3) throws DataAccessException;

   void setDataObject(WritableDataObject var1);

   DataObject getDataObject() throws DataAccessException;

   void setBulkTableNames(List var1);

   void setTableNames(List var1);

   List getBulkTableNames();

   List getTableNames();

   List getOrigTableNames();

   boolean isBulk();

   void filterDataObject(DataObject var1) throws DataAccessException;

   void suspend();

   void resume();
}
