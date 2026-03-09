package com.adventnet.persistence;

import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class OperationInfo implements Serializable, Immutable {
   private boolean bulk;
   private List selectQueries;
   private DataObject dataObject;
   private List tableNames;
   private List origTableNames;
   private List bulkTableNames;
   private List inputDeleteCriterias;
   private DeleteQuery inputDeleteQuery;
   private UpdateQuery inputUpdateQuery;
   private InsertQueryImpl inputInsertQuery;
   public static final int ALL = -1;
   public static final int ADD = 1;
   public static final int UPDATE = 2;
   public static final int DELETE = 3;
   public static final int ADD_UPDATE = 4;
   public static final int ADD_DELETE = 5;
   public static final int UPDATE_DELETE = 6;
   public static final int UPSERT = 7;
   private String dsName = null;
   private int operation = -1;
   private Map messageProperties = null;

   public boolean isBulk() {
      return this.bulk;
   }

   public void setBulk(boolean v) {
      this.bulk = v;
   }

   public List getSelectQueries() {
      return this.selectQueries;
   }

   public void setSelectQueries(List sqs) {
      this.selectQueries = sqs;
   }

   public DataObject getDataObject() {
      this.resetDeleteFlag(this.dataObject);
      return this.dataObject;
   }

   public void setDataObject(DataObject v) {
      this.dataObject = v;
   }

   public List getTableNames() {
      return this.tableNames;
   }

   public void setTableNames(List tableNames) {
      this.tableNames = tableNames;
   }

   public List getOrigTableNames() {
      return this.origTableNames;
   }

   public void setOrigTableNames(List tableNames) {
      this.origTableNames = tableNames;
   }

   public List getBulkTableNames() {
      return this.bulkTableNames;
   }

   public void setBulkTableNames(List tableNames) {
      this.bulkTableNames = tableNames;
   }

   public List getInputDeleteCriterias() {
      return this.inputDeleteCriterias;
   }

   public void setInputDeleteCriterias(List criteriaList) {
      this.inputDeleteCriterias = criteriaList;
   }

   public DeleteQuery getInputDeleteQuery() {
      return this.inputDeleteQuery;
   }

   public void setInputDeleteQuery(DeleteQuery query) {
      this.inputDeleteQuery = query;
   }

   public UpdateQuery getInputUpdateQuery() {
      return this.inputUpdateQuery;
   }

   public void setInputUpdateQuery(UpdateQuery query) {
      this.inputUpdateQuery = query;
   }

   public InsertQueryImpl getInputInsertQuery() {
      return this.inputInsertQuery;
   }

   public void setInputInsertQuery(InsertQueryImpl query) {
      this.inputInsertQuery = query;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append("<OperationInfo>\n");
      buf.append("<DSName>").append(this.dsName).append("</DSName>\n");
      buf.append("<OperationType>").append(this.getOperationString(this.operation)).append("</OperationType>\n");
      buf.append("<bulk>").append(this.bulk).append("</bulk>\n");
      buf.append("<SelectQueries>\n").append(this.selectQueries).append("</SelectQueries>\n");
      buf.append("<DataObject>\n").append(this.dataObject).append("</DataObject>\n");
      buf.append("<TableNames>\n").append(this.tableNames).append("</TableNames>\n");
      buf.append("<OriginalTableNames>\n").append(this.origTableNames).append("</OriginalTableNames>\n");
      buf.append("<BulkTableNames>\n").append(this.bulkTableNames).append("</BulkTableNames>\n");
      buf.append("<InputDeleteCriteria>\n").append(this.inputDeleteCriterias).append("</InputDeleteCriteria>\n");
      if (this.inputDeleteQuery != null) {
         buf.append("<InputDeleteQuery>\n").append(this.inputDeleteQuery).append("</InputDeleteQuery>\n");
      }

      if (this.inputUpdateQuery != null) {
         buf.append("<InputUpdateQuery>\n").append(this.inputUpdateQuery).append("</InputUpdateQuery>\n");
      }

      if (this.inputInsertQuery != null) {
         buf.append("<InputInsertQuery>\n").append(this.inputInsertQuery).append("</InputInsertQuery>\n");
      }

      buf.append("</OperationInfo>");
      return buf.toString();
   }

   @Override
   public boolean equals(Object info) {
      if (info == null) {
         return false;
      } else if (this == info) {
         return true;
      } else if (!(info instanceof OperationInfo)) {
         return false;
      } else {
         OperationInfo opInfo = (OperationInfo)info;
         if (opInfo.isBulk() != this.isBulk()) {
            return false;
         } else {
            if (this.getBulkTableNames() != null) {
               if (opInfo.getBulkTableNames() == null) {
                  return false;
               }

               if (!this.compareList(opInfo.getBulkTableNames(), this.getBulkTableNames())) {
                  return false;
               }
            } else if (opInfo.getBulkTableNames() != null && opInfo.getBulkTableNames().size() != 0) {
               return false;
            }

            if (this.getTableNames() != null) {
               if (opInfo.getTableNames() == null) {
                  return false;
               }

               if (!this.compareList(this.getTableNames(), opInfo.getTableNames())) {
                  return false;
               }
            } else if (opInfo.getTableNames() != null && opInfo.getTableNames().size() != 0) {
               return false;
            }

            if (this.getInputDeleteQuery() != null) {
               if (opInfo.getInputDeleteQuery() == null) {
                  return false;
               }

               if (!opInfo.getInputDeleteQuery().equals(this.getInputDeleteQuery())) {
                  return false;
               }
            } else if (opInfo.getInputDeleteQuery() != null) {
               return false;
            }

            if (this.getInputUpdateQuery() != null) {
               if (opInfo.getInputUpdateQuery() == null) {
                  return false;
               }

               if (!opInfo.getInputUpdateQuery().equals(this.getInputUpdateQuery())) {
                  return false;
               }
            } else if (opInfo.getInputUpdateQuery() != null) {
               return false;
            }

            if (this.getInputInsertQuery() != null) {
               if (opInfo.getInputInsertQuery() == null) {
                  return false;
               }

               if (!opInfo.getInputInsertQuery().equals(this.getInputInsertQuery())) {
                  return false;
               }
            } else if (opInfo.getInputInsertQuery() != null) {
               return false;
            }

            if (this.getDataObject() != null) {
               if (opInfo.getDataObject() == null) {
                  return false;
               }

               if (!opInfo.getDataObject().equals(this.getDataObject())) {
                  return false;
               }

               if (!this.compareList(this.getDataObject().getOperations(), opInfo.getDataObject().getOperations())) {
                  return false;
               }
            } else if (opInfo.getDataObject() != null) {
               return false;
            }

            return this.compareList(opInfo.getSelectQueries(), this.getSelectQueries());
         }
      }
   }

   private boolean compareList(List list1, List list2) {
      boolean equals = true;
      if (list1 == null) {
         equals = list2 == null;
      } else if (list2 == null) {
         equals = false;
      } else {
         int size = list1.size();
         if (list2.size() != size) {
            equals = false;
         } else {
            for (int i = 0; i < size; i++) {
               Object sq = list1.get(i);
               if (!list2.contains(sq)) {
                  equals = false;
                  break;
               }
            }
         }
      }

      return equals;
   }

   private void resetDeleteFlag(DataObject dObj) {
      if (dObj != null) {
         List actionInfos = dObj.getOperations();
         if (!actionInfos.isEmpty()) {
            for (ActionInfo info : actionInfos) {
               if (info.getOperation() == 3) {
                  Row row = info.getValue();
                  row.deletedAt = "-1";
               }
            }
         }
      }
   }

   private String getOperationString(int op) {
      switch (op) {
         case -1:
            return "ALL";
         case 0:
         default:
            return null;
         case 1:
            return "ADD";
         case 2:
            return "UPDATE";
         case 3:
            return "DELETE";
         case 4:
            return "ADD_UPDATE";
         case 5:
            return "ADD_DELETE";
         case 6:
            return "UPDATE_DELETE";
         case 7:
            return "UPSERT";
      }
   }

   private int getOperationInt(String op) {
      if (op.equals("ADD")) {
         return 1;
      } else if (op.equals("UPDATE")) {
         return 2;
      } else if (op.equals("DELETE")) {
         return 3;
      } else if (op.equals("ADD_UPDATE")) {
         return 4;
      } else if (op.equals("ADD_DELETE")) {
         return 5;
      } else if (op.equals("UPDATE_DELETE")) {
         return 6;
      } else {
         return op.equals("UPSERT") ? 7 : -1;
      }
   }

   public void setOperation(String operationType) {
      this.operation = this.getOperationInt(operationType);
   }

   public int getOperation() {
      return this.operation;
   }

   public void setDSName(String dataSourceName) {
      this.dsName = dataSourceName;
   }

   public String getDSName() {
      return this.dsName;
   }

   public void setMessageProperties(Map messageProps) {
      this.messageProperties = messageProps;
   }

   public Map getMessageProperties() {
      return this.messageProperties;
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      OperationInfo cloned = (OperationInfo)super.clone();
      if (this.dataObject != null) {
         cloned.dataObject = (DataObject)this.dataObject.clone();
      }

      if (this.selectQueries != null) {
         int sqSize = this.selectQueries.size();
         List newSQList = new ArrayList(sqSize);

         for (int i = 0; i < sqSize; i++) {
            SelectQuery thisQuery = (SelectQuery)this.selectQueries.get(i);
            SelectQuery newQuery = (SelectQuery)thisQuery.clone();
            newSQList.add(newQuery);
         }

         cloned.selectQueries = newSQList;
      }

      cloned.bulkTableNames = this.bulkTableNames != null ? new ArrayList(this.bulkTableNames) : new ArrayList();
      cloned.tableNames = this.tableNames != null ? new ArrayList(this.tableNames) : new ArrayList();
      cloned.origTableNames = this.origTableNames != null ? new ArrayList(this.origTableNames) : new ArrayList();
      cloned.bulk = this.bulk;
      return cloned;
   }
}
