package com.adventnet.model.table;

import com.adventnet.ds.query.Column;
import com.adventnet.idioms.tablenavigator.TableNavigatorModel;
import com.adventnet.model.Model;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;

public interface CVTableModel extends TableNavigatorModel, Model {
   int TABLE_LIST_COLUMN = -999;

   Column[] getColumns();

   void setColumns(Column[] var1);

   Object getRow(long var1);

   DataObject getDataObjectForRow(int[] var1) throws DataAccessException;

   int getColumnSQLClass(int var1);

   String getColSQLClass(int var1);
}
