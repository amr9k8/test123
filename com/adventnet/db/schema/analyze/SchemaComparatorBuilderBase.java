package com.adventnet.db.schema.analyze;

import com.adventnet.db.adapter.DBAdapter;
import java.util.List;
import javax.sql.DataSource;

class SchemaComparatorBuilderBase<GeneratorT extends SchemaComparatorBuilderBase<GeneratorT>> {
   private SchemaComparatorObject compObj;

   public SchemaComparatorBuilderBase(SchemaComparatorObject compObj) {
      this.compObj = compObj;
   }

   public SchemaComparatorObject getInstance() {
      return this.compObj;
   }

   public GeneratorT setDataSource(DataSource ds) {
      this.getInstance().setSrcDataSource(ds);
      return (GeneratorT)this;
   }

   public GeneratorT setDBAdapter(DBAdapter dba) {
      this.getInstance().setSrcDBAdapter(dba);
      return (GeneratorT)this;
   }

   public GeneratorT withDBType(SchemaAnalyzerUtil.DBType type) {
      this.getInstance().setSrcDBType(type);
      return (GeneratorT)this;
   }

   public GeneratorT setSrcDataSource(DataSource ds) {
      this.getInstance().setSrcDataSource(ds);
      return (GeneratorT)this;
   }

   public GeneratorT setDestDataSource(DataSource ds) {
      this.getInstance().setDestDataSource(ds);
      return (GeneratorT)this;
   }

   public GeneratorT setSrcDBAdapter(DBAdapter dba) {
      this.getInstance().setSrcDBAdapter(dba);
      return (GeneratorT)this;
   }

   public GeneratorT setDestDBAdapter(DBAdapter dba) {
      this.getInstance().setDestDBAdapter(dba);
      return (GeneratorT)this;
   }

   public GeneratorT withSrcDBType(SchemaAnalyzerUtil.DBType type) {
      this.getInstance().setSrcDBType(type);
      return (GeneratorT)this;
   }

   public GeneratorT withDestDBType(SchemaAnalyzerUtil.DBType type) {
      this.getInstance().setDestDBType(type);
      return (GeneratorT)this;
   }

   public GeneratorT usingSchemaComparatorHandler(SchemaComparatorHandler handler) {
      this.getInstance().setComparatorHandler(handler);
      return (GeneratorT)this;
   }

   public GeneratorT WithTableNames(List<String> list) {
      this.getInstance().setTableNames(list);
      return (GeneratorT)this;
   }

   public GeneratorT withComparatorType(SchemaComparator.ComparatorType ctype) {
      this.getInstance().setComparatorType(ctype);
      return (GeneratorT)this;
   }

   public GeneratorT exitOnFirstDiff(boolean exit) {
      this.getInstance().exitOnFirstDiff(exit);
      return (GeneratorT)this;
   }
}
