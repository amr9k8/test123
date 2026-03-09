package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SortColumn;
import java.io.Serializable;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;

public interface DataObject extends Serializable, Cloneable {
   void addRow(Row var1) throws DataAccessException;

   void updateRow(Row var1) throws DataAccessException;

   void updateBlindly(Row var1) throws DataAccessException;

   void deleteRow(Row var1) throws DataAccessException;

   void deleteRows(String var1, Criteria var2) throws DataAccessException;

   void deleteRows(String var1, Row var2) throws DataAccessException;

   void deleteRowIgnoreFK(Row var1) throws DataAccessException;

   void deleteRowsIgnoreFK(String var1, Criteria var2) throws DataAccessException;

   void deleteRowsIgnoreFK(String var1, Row var2) throws DataAccessException;

   List getTableNames() throws DataAccessException;

   boolean containsTable(String var1) throws DataAccessException;

   void addJoin(Join var1) throws DataAccessException;

   boolean hasJoin(Join var1);

   boolean removeJoin(Join var1);

   Iterator getRows(String var1) throws DataAccessException;

   Iterator getRows(String var1, Row var2) throws DataAccessException;

   Iterator getRows(String var1, Row var2, Join var3) throws DataAccessException;

   Iterator getRows(String var1, Criteria var2) throws DataAccessException;

   Iterator getRows(String var1, Criteria var2, Join var3) throws DataAccessException;

   Row getFirstRow(String var1) throws DataAccessException;

   /** @deprecated */
   Row getFirstRow(String var1, Row var2) throws DataAccessException;

   /** @deprecated */
   Row getFirstRow(String var1, Row var2, Join var3) throws DataAccessException;

   Row getLastRow(String var1) throws DataAccessException;

   Row getRow(String var1) throws DataAccessException;

   Row getRow(String var1, Row var2) throws DataAccessException;

   Row getRow(String var1, Row var2, Join var3) throws DataAccessException;

   Iterator get(String var1, String var2) throws DataAccessException;

   Iterator get(String var1, int var2) throws DataAccessException;

   Object getFirstValue(String var1, String var2) throws DataAccessException;

   Object getFirstValue(String var1, int var2) throws DataAccessException;

   void set(String var1, String var2, Object var3) throws DataAccessException;

   void set(String var1, int var2, Object var3) throws DataAccessException;

   void set(String var1, String var2, Object var3, Criteria var4) throws DataAccessException;

   void set(String var1, int var2, Object var3, Criteria var4) throws DataAccessException;

   void set(String var1, String var2, Object var3, Row var4) throws DataAccessException;

   void set(String var1, int var2, Object var3, Row var4) throws DataAccessException;

   DataObject getDataObject(List var1, Row var2) throws DataAccessException;

   List getOperations();

   @Override
   Object clone();

   void validate() throws DataAccessException;

   void merge(DataObject var1) throws DataAccessException;

   void merge(DataObject var1, boolean var2) throws DataAccessException;

   boolean isEmpty();

   boolean isValidated();

   void append(DataObject var1) throws DataAccessException;

   Row findRow(Row var1) throws DataAccessException;

   DataObject diff(DataObject var1) throws DataAccessException;

   DataObject diff(DataObject var1, boolean var2) throws DataAccessException;

   int size(String var1);

   Row getRow(String var1, Criteria var2) throws DataAccessException;

   Row getRow(String var1, Criteria var2, Join var3) throws DataAccessException;

   Object getValue(String var1, int var2, Row var3) throws DataAccessException;

   Object getValue(String var1, String var2, Row var3) throws DataAccessException;

   Object getValue(String var1, int var2, Row var3, Join var4) throws DataAccessException;

   Object getValue(String var1, String var2, Row var3, Join var4) throws DataAccessException;

   Object getValue(String var1, int var2, Criteria var3) throws DataAccessException;

   Object getValue(String var1, String var2, Criteria var3) throws DataAccessException;

   void sortRows(String var1, SortColumn... var2) throws DataAccessException;

   DataObject dataClone() throws IllegalArgumentException, DataAccessException, MetaDataException;

   DataObject dataClone(DODataCloneHandler var1) throws IllegalArgumentException, DataAccessException, MetaDataException;

   DataObject getDataObject(String var1, Criteria var2) throws DataAccessException;

   Iterator<Row> getAddedRows(String var1);

   Iterator<Row> getUpdatedRows(String var1);

   Iterator<Row> getDeletedRows(String var1);

   Stream<Row> getRowsAsStream(String var1) throws DataAccessException;

   Stream<Row> getRowsAsStream(String var1, Row var2) throws DataAccessException;

   Stream<Row> getRowsAsStream(String var1, Row var2, Join var3) throws DataAccessException;

   Stream<Row> getRowsAsStream(String var1, Criteria var2) throws DataAccessException;

   Stream<Row> getRowsAsStream(String var1, Criteria var2, Join var3) throws DataAccessException;
}
