package com.adventnet.db.schema.analyze;

import com.adventnet.db.adapter.DBAdapter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import org.json.JSONArray;

public class SchemaComparatorObject {
   private DBAdapter srcDBAdapter;
   private DBAdapter destDBAdapter;
   private DataSource srcDataSource;
   private DataSource destDataSource;
   private SchemaAnalyzerUtil.DBType srcDBType;
   private SchemaAnalyzerUtil.DBType destDBType;
   private SchemaComparator.ComparatorType type;
   private SchemaComparatorHandler handler;
   private List<String> tableNames = new ArrayList<>();
   private Map<String, JSONArray> tableVsdiff = new ConcurrentHashMap<>();
   private boolean exitOnFirstDiff = false;

   public void setDBAdapter(DBAdapter adapter) {
      this.srcDBAdapter = adapter;
   }

   public DBAdapter getDBAdapter() {
      return this.srcDBAdapter;
   }

   public void setDataSource(DataSource ds) {
      this.srcDataSource = ds;
   }

   public DataSource getDataSource() {
      return this.srcDataSource;
   }

   public void setDBType(SchemaAnalyzerUtil.DBType type) {
      this.srcDBType = type;
   }

   public SchemaAnalyzerUtil.DBType getDBType() {
      return this.srcDBType;
   }

   public void setSrcDBAdapter(DBAdapter adapter) {
      this.srcDBAdapter = adapter;
   }

   public void setDestDBAdapter(DBAdapter adapter) {
      this.destDBAdapter = adapter;
   }

   public DBAdapter getSrcDBAdapter() {
      return this.srcDBAdapter;
   }

   public DBAdapter getDestDBAdapter() {
      return this.destDBAdapter;
   }

   public void setSrcDataSource(DataSource ds) {
      this.srcDataSource = ds;
   }

   public void setDestDataSource(DataSource ds) {
      this.destDataSource = ds;
   }

   public DataSource getSrcDataSource() {
      return this.srcDataSource;
   }

   public DataSource getDestDataSource() {
      return this.destDataSource;
   }

   public void setSrcDBType(SchemaAnalyzerUtil.DBType type) {
      this.srcDBType = type;
   }

   public void setDestDBType(SchemaAnalyzerUtil.DBType type) {
      this.destDBType = type;
   }

   public SchemaAnalyzerUtil.DBType getSrcDBType() {
      return this.srcDBType;
   }

   public SchemaAnalyzerUtil.DBType getDestDBType() {
      return this.destDBType;
   }

   public void setComparatorType(SchemaComparator.ComparatorType ctype) {
      this.type = ctype;
   }

   public SchemaComparator.ComparatorType getComparatorType() {
      return this.type;
   }

   public void setComparatorHandler(SchemaComparatorHandler shandler) {
      this.handler = shandler;
   }

   public SchemaComparatorHandler getComparatorHandler() {
      return this.handler;
   }

   public void setTableNames(List<String> list) {
      this.tableNames = list;
   }

   public List<String> getTableNames() {
      return this.tableNames;
   }

   public Map<String, JSONArray> getTableVsDiffMap() {
      return this.tableVsdiff;
   }

   public void exitOnFirstDiff(boolean exit) {
      this.exitOnFirstDiff = exit;
   }

   public boolean whetherToexitOnFirstDiff() {
      return this.exitOnFirstDiff;
   }

   public void setTableVsDiffMap(Map<String, JSONArray> map) {
      this.tableVsdiff = map;
   }
}
