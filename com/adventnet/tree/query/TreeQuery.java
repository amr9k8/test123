package com.adventnet.tree.query;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;

public interface TreeQuery extends SelectQuery, Cloneable {
   Row getStartingParentKey();

   void compile(DataObject var1) throws QueryConstructionException, MetaDataException, DataAccessException;

   boolean isCompiled();

   DataObject getTreeDefinition();

   void setTreeDefinition(DataObject var1);

   Row getTreeIdentifier();

   String getTreeType();

   int getDepth();

   SelectQuery getSelectQuery(String var1);

   void setSelectQuery(SelectQuery var1);

   TreeQuery getTreeQuery(Row var1);
}
