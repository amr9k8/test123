package com.adventnet.ds.query1;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.swissqlapi.SwisSQLAPI;
import com.adventnet.swissqlapi.sql.exception.ConvertException;
import com.adventnet.swissqlapi.sql.parser.ParseException;
import com.adventnet.swissqlapi.sql.statement.delete.DeleteQueryStatement;
import com.adventnet.swissqlapi.sql.statement.select.FromTable;
import com.adventnet.swissqlapi.sql.statement.select.TableColumn;
import com.adventnet.swissqlapi.sql.statement.select.WhereColumn;
import com.adventnet.swissqlapi.sql.statement.select.WhereExpression;
import com.adventnet.swissqlapi.sql.statement.select.WhereItem;
import com.adventnet.swissqlapi.sql.statement.update.TableClause;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.logging.Logger;

public class DeleteSqlObject {
   private static final Logger LOGGER = Logger.getLogger(DeleteSqlObject.class.getName());
   private DeleteQueryStatement dqs = null;
   private List<String> tableNames = new ArrayList<>();
   private Map<String, FromTable> fromTableMap = new HashMap<>();
   private Map sasMap = null;
   private static final String OPEN_BRACE = "(";
   private static final String CLOSE_BRACE = ")";

   public static void main(String[] args) throws Exception {
      DeleteSqlObject ds = new DeleteSqlObject(args[0]);
      if (ds != null) {
         LOGGER.info("OVER");
      }
   }

   public DeleteSqlObject(String sql) throws ParseException, ConvertException, DataAccessException {
      this.dqs = (DeleteQueryStatement)new SwisSQLAPI(sql).parse();
      if (this.dqs.getFromClause() != null) {
         for (FromTable fromTable : this.dqs.getFromClause().getFromItemList()) {
            this.rightjoinCheck(fromTable);
            Object tableName = fromTable.getTableName();
            if (tableName instanceof String) {
               this.fromTableMap.put((String)tableName, fromTable);
            }
         }

         this.tableNames = PersistenceUtil.sortTables(new ArrayList<>(this.fromTableMap.keySet()));
      } else {
         List tables = this.dqs.getTableExpression().getTableClauseList();
         List<String> tmpList = new ArrayList<>();

         for (Object table : tables) {
            if (table instanceof TableClause) {
               tmpList.add(((TableClause)table).getTableObject().getTableName());
            }
         }

         this.tableNames = PersistenceUtil.sortTables(tmpList);
      }
   }

   public List<String> getTableNames() {
      return this.tableNames;
   }

   public void setSasMap(Map sasMap) {
      this.sasMap = sasMap;
   }

   public void doScoping() {
      if (this.sasMap != null) {
         WhereExpression scopeWhereExp = this.brace(this.formSasWhereExp());
         WhereExpression whereExp = this.dqs.getWhereExpression();
         if (whereExp == null && scopeWhereExp != null) {
            this.dqs.setWhereClause(scopeWhereExp);
         } else {
            WhereExpression newWhereExp = new WhereExpression();
            newWhereExp.addWhereExpression(this.brace(whereExp));
            if (scopeWhereExp != null) {
               newWhereExp.addOperator("AND");
               newWhereExp.addWhereExpression(scopeWhereExp);
            }

            this.dqs.setWhereClause(newWhereExp);
         }
      }
   }

   public String getSQL(String dialect) throws ConvertException {
      if (dialect == null) {
         throw new IllegalArgumentException("dialect paramter cannot be null");
      } else if (dialect.contains("mysql")) {
         return this.dqs.toMySQLString();
      } else if (dialect.contains("oracle")) {
         return this.dqs.toOracleString();
      } else if (dialect.contains("mssql")) {
         return this.dqs.toMSSQLServerString();
      } else if (dialect.contains("postgres")) {
         return this.dqs.toPostgreSQLString();
      } else {
         throw new UnsupportedOperationException("This dialect " + dialect + " is not supported");
      }
   }

   private WhereExpression formSasWhereExp() {
      ColumnDefinition sasColumn = (ColumnDefinition)this.sasMap.get("scopeColumn");
      if (sasColumn == null) {
         LOGGER.severe("sas column is null. So SAS Scoping criteria will not be append");
         return null;
      } else {
         TableColumn table = this.formTableColumn(this.fromTableMap.get(sasColumn.getTableName()), sasColumn);
         WhereExpression whereExp = new WhereExpression();
         whereExp.addWhereItem(this.formWhereItem(table, ">=", this.sasMap.get("sas_start_id").toString()));
         whereExp.addOperator("AND");
         whereExp.addWhereItem(this.formWhereItem(table, "<=", this.sasMap.get("sas_end_id").toString()));
         return whereExp;
      }
   }

   private WhereItem formWhereItem(TableColumn table, String operator, String value) {
      WhereColumn lhs = new WhereColumn();
      lhs.setColumnExpression(this.singletonVector(table));
      WhereColumn rhs = new WhereColumn();
      rhs.setColumnExpression(this.singletonVector(value));
      WhereItem whereItem = new WhereItem();
      whereItem.setLeftWhereExp(lhs);
      whereItem.setOperator(operator);
      whereItem.setRightWhereExp(rhs);
      return whereItem;
   }

   public TableColumn formTableColumn(FromTable fromTable, ColumnDefinition columnDefn) {
      TableColumn tableColumn = new TableColumn();
      String tableName = columnDefn.getTableName();
      if (fromTable != null && fromTable.getAliasName() != null) {
         tableName = fromTable.getAliasName();
      }

      tableColumn.setTableName(tableName);
      tableColumn.setColumnName(columnDefn.getColumnName());
      return tableColumn;
   }

   public <T> Vector<T> singletonVector(T obj) {
      Vector<T> toRet = new Vector<>(1);
      toRet.add(obj);
      return toRet;
   }

   private void rightjoinCheck(FromTable fromTable) {
      String join = fromTable.getJoinClause();
      if (join != null && join.toLowerCase().contains("right")) {
         throw new IllegalArgumentException("Delete Query having 'right join' is not supported");
      }
   }

   private WhereExpression brace(WhereExpression whereExp) {
      if (whereExp == null) {
         return null;
      } else {
         whereExp.setOpenBrace("(");
         whereExp.setCloseBrace(")");
         return whereExp;
      }
   }
}
