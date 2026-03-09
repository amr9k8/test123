package com.adventnet.ds.query.util;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.CaseExpression;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CommonTableExpression;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.LocaleColumn;
import com.adventnet.ds.query.Operation;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import java.util.List;
import java.util.function.BiPredicate;

public class TypeUtil {
   public static void setType(String tableName, Column column) {
      ColumnDefinition colDef = column.getDefinition();
      if ((column.getType() == 1111 || colDef == null || colDef.getColumnID() != null) && !(column instanceof Function) && !(column instanceof Operation)) {
         setColumnNameAndIndex(tableName, column);
         TableDefinition tableDefinition = getTableDefinition(tableName);
         ColumnDefinition cd = null;
         cd = tableDefinition.getColumnDefinitionByName(column.getColumnName());
         if (cd != null) {
            if (!(column instanceof CaseExpression)) {
               column.setDefinition(cd);
            }
         } else if (!column.getColumnName().equals("<DUMMY_COLUMN>")) {
            throw new IllegalArgumentException("Unknown Column " + column.getColumnName() + " specified");
         }

         if (column.getType() == 1111) {
            column.setType(getSQLType(tableName, column.getColumnName()));
         }

         if (column.getDataType() == null) {
            if (cd != null) {
               column.setDataType(cd.getDataType());
            } else {
               column.setDataType("CHAR");
            }
         }
      }
   }

   public static void setColumnNameAndIndex(String tableName, Column column) {
      String columnName = column.getColumnName();
      int columnIndex = column.getColumnIndex();
      TableDefinition tableDefinition = getTableDefinition(tableName);
      if (tableDefinition == null) {
         throw new IllegalArgumentException("Unknown table name specified " + tableName);
      } else {
         if (columnName == null) {
            columnName = tableDefinition.getColumnNames().get(columnIndex - 1);
            column.setColumnName(columnName);
            if (column.getColumnAlias() == null) {
               column.setColumnAlias(columnName);
            }
         } else if (columnIndex == -1) {
            column.setColumnIndex(tableDefinition.getColumnIndex(columnName));
         }
      }
   }

   public static boolean setType(String tableAlias, Column column, List<Table> tableList) {
      if (tableList != null && tableList.size() != 0) {
         if (column instanceof Function) {
            if (column.getType() == 1111) {
               column.setType(1);
            }

            Function function = (Function)column;

            for (Object arg : function.getFunctionArguments()) {
               if (arg instanceof Criteria) {
                  setTypeForCriteria((Criteria)arg, tableList, null);
               } else if (!(arg instanceof Function.ReservedParameter) && arg instanceof Column) {
                  setType(((Column)arg).getTableAlias(), (Column)arg, tableList);
               }
            }

            return true;
         } else if (column instanceof Operation) {
            if (column.getType() == 1111) {
               column.setType(1);
            }

            Operation operation = (Operation)column;
            if (operation.getLHSArgument() instanceof Column) {
               setType(((Column)operation.getLHSArgument()).getTableAlias(), (Column)operation.getLHSArgument(), tableList);
            }

            if (operation.getRHSArgument() instanceof Column) {
               setType(((Column)operation.getRHSArgument()).getTableAlias(), (Column)operation.getRHSArgument(), tableList);
            }

            return true;
         } else if (column instanceof DerivedColumn) {
            DerivedColumn dc = (DerivedColumn)column;
            SelectQuery subQuery = (SelectQuery)dc.getSubQuery();
            Column sqColumn = subQuery.getSelectColumns().get(0);
            subQuery.processDataType();
            if (column.getType() == 1111) {
               column.setType(sqColumn.getType());
            }

            return true;
         } else if (column instanceof CaseExpression) {
            CaseExpression ce = (CaseExpression)column;

            for (CaseExpression.WhenExpr we : ce.getWhenExpressions()) {
               if (we.getExpr() instanceof Criteria) {
                  setTypeForCriteria((Criteria)we.getExpr(), tableList, null);
               } else if (we.getExpr() instanceof Column) {
                  Column modifiedColumn = (Column)we.getExpr();
                  setType(modifiedColumn.getTableAlias(), modifiedColumn, tableList);
               }

               if (we.getValue() instanceof Column) {
                  Column modifiedColumn = (Column)we.getValue();
                  setType(modifiedColumn.getTableAlias(), modifiedColumn, tableList);
               }

               ce.validateValue(we.getValue());
            }

            if (ce.getElseVal() != null) {
               if (ce.getElseVal() instanceof Column) {
                  Column modifiedColumn = (Column)ce.getElseVal();
                  setType(modifiedColumn.getTableAlias(), modifiedColumn, tableList);
               }

               ce.validateValue(ce.getElseVal());
            }

            if (ce.getCaseColumn() != null) {
               Column caseColumn = ce.getCaseColumn();
               setType(caseColumn.getTableAlias(), caseColumn, tableList);
            }

            if (column.getTableAlias() != null) {
               Table table = getTable(column.getTableAlias(), tableList);
               if (table instanceof DerivedTable) {
                  setDerivedTablesColumnType((DerivedTable)table, column);
               } else if (table instanceof CommonTableExpression) {
                  setCommonTableExpressionColumnType((CommonTableExpression)table, column);
               } else {
                  setType(table.getTableName(), column);
               }
            }

            return true;
         } else if (column.getColumn() != null) {
            Column modifiedColumn = column;

            while (modifiedColumn.getColumn() != null) {
               modifiedColumn = modifiedColumn.getColumn();
            }

            setType(modifiedColumn.getTableAlias(), modifiedColumn, tableList);
            setFuncColType(column, modifiedColumn.getType());
            return true;
         } else {
            if (column.getTableAlias() != null && (column.getColumnName() == null || !column.getColumnName().equals("*"))) {
               Table table = getTable(column.getTableAlias(), tableList);
               if (table == null) {
                  throw new IllegalArgumentException(
                     "Table name '" + column.getTableAlias() + "' given in a column is not present in the query tablelist: " + tableList
                  );
               }

               if (null != table) {
                  if (table instanceof DerivedTable) {
                     setDerivedTablesColumnType((DerivedTable)table, column);
                  } else if (table instanceof CommonTableExpression) {
                     setCommonTableExpressionColumnType((CommonTableExpression)table, column);
                  } else {
                     setType(table.getTableName(), column);
                  }

                  return true;
               }
            }

            return false;
         }
      } else {
         setType(tableAlias, column);
         return true;
      }
   }

   public static void setCommonTableExpressionColumnType(CommonTableExpression table, Column column) {
      Query subQuery = table.getQuery();
      List<Column> selectColumns = null;
      if (subQuery instanceof SelectQuery) {
         SelectQuery sQuery = (SelectQuery)subQuery;
         selectColumns = sQuery.getSelectColumns();
      } else if (subQuery instanceof UnionQuery) {
         UnionQuery uQuery = (UnionQuery)subQuery;
         selectColumns = uQuery.getSelectColumns();
      }

      int columnIndex = column.getColumnIndex();
      String colName = column.getColumnName();
      if (selectColumns.size() != 1 || !selectColumns.get(0).getColumnAlias().equals("*")) {
         int colindex;
         if (columnIndex != -1 && colName == null) {
            colindex = columnIndex - 1;
            if (table.getColumns().isEmpty()) {
               String colNames = selectColumns.get(columnIndex - 1).getColumnAlias();
               column.setColumnName(colNames);
               if (column.getColumnAlias() == null) {
                  column.setColumnAlias(colNames);
               }
            } else {
               String setColumnName = table.getColumns().get(columnIndex - 1);
               column.setColumnName(setColumnName);
               if (column.getColumnAlias() == null) {
                  column.setColumnAlias(setColumnName);
               }
            }
         } else {
            if (!table.getColumns().isEmpty() && !table.getColumns().stream().anyMatch(colName::equals)
               || table.getColumns().isEmpty() && !selectColumns.stream().map(col -> {
                  return col.getColumnAlias();
               }).anyMatch(colName::equals)) {
               throw new UnsupportedOperationException("columnname : " + colName + ", specified was not mentioned in the CTE columns/sub query");
            }

            if (table.getColumns().isEmpty()) {
               BiPredicate<Column, String> pred = (col, expString) -> {
                  return expString.equals(col.getColumnAlias());
               };
               colindex = selectColumns.indexOf(selectColumns.stream().filter(col -> {
                  return pred.test(col, colName);
               }).findFirst().get());
            } else {
               colindex = table.getColumns().indexOf(colName);
            }
         }

         if (column.getType() == 1111) {
            column.setDataType(selectColumns.get(colindex).getDataType());
            column.setType(selectColumns.get(colindex).getType());
         }
      }
   }

   public static void setDerivedTablesColumnType(DerivedTable dt, Column column) {
      Query subQuery = dt.getSubQuery();
      QueryUtil.setDataType(subQuery);
      List<Column> selectColumns = null;
      if (subQuery instanceof SelectQuery) {
         SelectQuery sQuery = (SelectQuery)subQuery;
         selectColumns = sQuery.getSelectColumns();
      } else if (subQuery instanceof UnionQuery) {
         UnionQuery uQuery = (UnionQuery)subQuery;
         selectColumns = uQuery.getSelectColumns();
      }

      for (int j = 0; j < selectColumns.size(); j++) {
         Column subQueryColumn = selectColumns.get(j);
         String columnName = subQueryColumn.getColumnAlias();
         if (columnName == null) {
            Column fnColumn = subQueryColumn.getColumn();
            if (fnColumn != null) {
               columnName = fnColumn.getColumnAlias();
               if (columnName == null) {
                  columnName = fnColumn.getColumnName();
               }
            } else {
               columnName = subQueryColumn.getColumnName();
            }
         }

         if (columnName.equals(column.getColumnName()) && column.getType() == 1111) {
            column.setType(subQueryColumn.getType());
            column.setDataType(subQueryColumn.getDataType());
         }
      }
   }

   public static void setFuncColType(Column column, int type) {
      int function = column.getFunction();
      if (column.getType() == 1111) {
         if (function == 2) {
            column.setType(4);
         } else if (function == 6) {
            column.setType(8);
         } else {
            column.setType(type);
         }
      }
   }

   public static Table getTable(String tableAlias, List<Table> tableList) {
      if (tableList != null) {
         for (Table table : tableList) {
            String aliasInTable = table.getTableAlias();
            if (table instanceof ArchiveTable) {
               aliasInTable = ((ArchiveTable)table).getArchiveTableAlias();
            }

            if (aliasInTable.equals(tableAlias)) {
               return table;
            }
         }
      }

      return null;
   }

   public static boolean setType(String tableAlias, Column column, List tableList, SelectQuery sq) {
      boolean typeSet = setType(column.getTableAlias(), column, tableList);
      if (!typeSet) {
         return null != sq.getParent() ? setType(tableAlias, column, sq.getParent().getTableList(), sq.getParent()) : false;
      } else {
         return true;
      }
   }

   public static void setTypeForCriteria(Criteria criteria, List<Table> tableList, SelectQuery sq) {
      if (criteria != null) {
         Criteria leftCriteria = criteria.getLeftCriteria();
         Criteria rightCriteria = criteria.getRightCriteria();
         if (leftCriteria == null && rightCriteria == null) {
            Column column = criteria.getColumn();
            if (column instanceof LocaleColumn) {
               column = ((LocaleColumn)column).getColumn();
            }

            if (column instanceof DerivedColumn) {
               DerivedColumn dc = (DerivedColumn)column;
               SelectQuery subQuery = (SelectQuery)dc.getSubQuery();
               Column sqColumn = subQuery.getSelectColumns().get(0);
               QueryUtil.setDataType(subQuery);
               if (dc.getType() == 1111) {
                  dc.setType(sqColumn.getType());
               }

               return;
            }

            if (column instanceof Function) {
               Function function = (Function)column;

               for (Object arg : function.getFunctionArguments()) {
                  if (arg instanceof Criteria) {
                     QueryUtil.setTypeForCriteria((Criteria)arg, tableList);
                  } else if (!(arg instanceof Function.ReservedParameter) && arg instanceof Column) {
                     setType(((Column)arg).getTableAlias(), (Column)arg, tableList);
                  }
               }
            } else if (column instanceof Operation) {
               Operation operation = (Operation)column;
               if (operation.getLHSArgument() instanceof Column) {
                  setType(((Column)operation.getLHSArgument()).getTableAlias(), (Column)operation.getLHSArgument(), tableList);
               }

               if (operation.getRHSArgument() instanceof Column) {
                  setType(((Column)operation.getRHSArgument()).getTableAlias(), (Column)operation.getRHSArgument(), tableList);
               }
            } else {
               Table table = getTable(column.getTableAlias(), tableList);
               if (null != tableList && table instanceof DerivedTable) {
                  setDerivedTablesColumnType((DerivedTable)table, column);
               } else if (null != tableList && table instanceof CommonTableExpression) {
                  setCommonTableExpressionColumnType((CommonTableExpression)table, column);
               } else if (!setType(column.getTableAlias(), column, tableList, sq)) {
                  throw new IllegalArgumentException("Invalid Table alias " + column.getTableAlias() + " specified ");
               }
            }

            if (criteria.getValue() instanceof DerivedColumn) {
               DerivedColumn dc = (DerivedColumn)criteria.getValue();
               SelectQuery subQuery = (SelectQuery)dc.getSubQuery();
               Column sqColumn = subQuery.getSelectColumns().get(0);
               QueryUtil.setDataType(subQuery);
               if (dc.getType() == 1111) {
                  dc.setType(sqColumn.getType());
               }

               return;
            }

            if (criteria.getValue() instanceof Function) {
               Function function = (Function)criteria.getValue();

               for (Object argx : function.getFunctionArguments()) {
                  if (argx instanceof Criteria) {
                     QueryUtil.setTypeForCriteria((Criteria)argx, tableList);
                  } else if (!(argx instanceof Function.ReservedParameter) && argx instanceof Column) {
                     setType(((Column)argx).getTableAlias(), (Column)argx, tableList);
                  }
               }
            } else if (criteria.getValue() instanceof Operation) {
               Operation operationx = (Operation)criteria.getValue();
               if (operationx.getLHSArgument() instanceof Column) {
                  setType(((Column)operationx.getLHSArgument()).getTableAlias(), (Column)operationx.getLHSArgument(), tableList);
               }

               if (operationx.getRHSArgument() instanceof Column) {
                  setType(((Column)operationx.getRHSArgument()).getTableAlias(), (Column)operationx.getRHSArgument(), tableList);
               }
            } else if (criteria.getValue() instanceof Column) {
               Table table = getTable(((Column)criteria.getValue()).getTableAlias(), tableList);
               if (table instanceof DerivedTable) {
                  setDerivedTablesColumnType((DerivedTable)table, (Column)criteria.getValue());
               } else if (table instanceof CommonTableExpression) {
                  setCommonTableExpressionColumnType((CommonTableExpression)table, (Column)criteria.getValue());
               } else {
                  Column valCol = (Column)criteria.getValue();
                  setType(valCol.getTableAlias(), valCol, tableList);
               }
            } else {
               String strValue = criteria.getValue() == null ? "" : criteria.getValue().toString();
               if (!strValue.startsWith("${") || !strValue.endsWith("}")) {
                  criteria.transformValue();
               }
            }
         } else {
            if (leftCriteria != null) {
               setTypeForCriteria(leftCriteria, tableList, sq);
            }

            if (rightCriteria != null) {
               setTypeForCriteria(rightCriteria, tableList, sq);
            }
         }
      }
   }

   public static TableDefinition getTableDefinition(String tableName) {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var2) {
         throw new RuntimeException(var2.getMessage(), var2);
      }
   }

   public static int getSQLType(String tableName, String columnName) {
      TableDefinition tabDefn = getTableDefinition(tableName);
      if (tabDefn == null) {
         throw new IllegalArgumentException("Check whether the tablename " + tableName + " is correct or the respective data-dictionary has been loaded.");
      } else {
         ColumnDefinition colDefn = tabDefn.getColumnDefinitionByName(columnName);
         String dataType = colDefn != null ? colDefn.getDataType() : "CHAR";
         return MetaDataUtil.getJavaSQLType(dataType);
      }
   }
}
