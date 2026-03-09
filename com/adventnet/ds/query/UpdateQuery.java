package com.adventnet.ds.query;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public interface UpdateQuery extends Serializable, Cloneable {
   String getTableName();

   Criteria getCriteria();

   void setCriteria(Criteria var1);

   Map getUpdateColumns();

   void setUpdateColumn(String var1, Object var2);

   void addJoin(Join var1);

   List<Join> getJoins();

   List<Table> getTableList();

   @Override
   Object clone();

   List<CommonTableExpression> getCteList();
}
