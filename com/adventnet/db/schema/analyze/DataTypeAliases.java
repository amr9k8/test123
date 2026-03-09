package com.adventnet.db.schema.analyze;

public class DataTypeAliases {
   public static DataTypeAliases.AliasesType getDataTypeAliases(SchemaAnalyzerUtil.DBType dbType, String dataType) {
      if (dbType == SchemaAnalyzerUtil.DBType.POSTGRES) {
         for (DataTypeAliases.PostgresAliases aliase : DataTypeAliases.PostgresAliases.values()) {
            if (aliase.name().equalsIgnoreCase(dataType)) {
               return aliase;
            }
         }
      } else if (dbType == SchemaAnalyzerUtil.DBType.MYSQL) {
         for (DataTypeAliases.MysqlAliases aliasex : DataTypeAliases.MysqlAliases.values()) {
            if (aliasex.name().equalsIgnoreCase(dataType)) {
               return aliasex;
            }
         }
      } else if (dbType == SchemaAnalyzerUtil.DBType.MSSQL) {
         for (DataTypeAliases.MssqlAliases aliasexx : DataTypeAliases.MssqlAliases.values()) {
            if (aliasexx.name().equalsIgnoreCase(dataType)) {
               return aliasexx;
            }
         }
      }

      return null;
   }

   interface AliasesType {
      boolean contains(String var1);

      String getName();
   }

   public static enum MssqlAliases implements DataTypeAliases.AliasesType {
      DOUBLEPRECISION(new String[]{"FLOAT"}),
      FLOAT(new String[]{"REAL"});

      String[] aliases;

      private MssqlAliases(String[] aliases) {
         this.aliases = aliases;
      }

      @Override
      public boolean contains(String aliaseName) {
         for (String name : this.aliases) {
            if (name.equalsIgnoreCase(aliaseName)) {
               return true;
            }
         }

         return false;
      }

      @Override
      public String getName() {
         return this.name();
      }
   }

   public static enum MysqlAliases implements DataTypeAliases.AliasesType {
      TINYINT(new String[]{"BIT"}),
      BOOLEAN(new String[]{"BIT"});

      String[] aliases;

      private MysqlAliases(String[] aliases) {
         this.aliases = aliases;
      }

      @Override
      public boolean contains(String aliaseName) {
         for (String name : this.aliases) {
            if (name.equalsIgnoreCase(aliaseName)) {
               return true;
            }
         }

         return false;
      }

      @Override
      public String getName() {
         return this.name();
      }
   }

   public static enum PostgresAliases implements DataTypeAliases.AliasesType {
      INT(new String[]{"int", "int4"}),
      BIGINT(new String[]{"int8"}),
      DECIMAL(new String[]{"numeric"}),
      REAL(new String[]{"float4"}),
      BOOLEAN(new String[]{"bool"}),
      SMALLINT(new String[]{"int2"}),
      DOUBLEPRECISION(new String[]{"float8"});

      String[] aliases;

      private PostgresAliases(String[] aliases) {
         this.aliases = aliases;
      }

      @Override
      public boolean contains(String aliaseName) {
         for (String name : this.aliases) {
            if (name.equalsIgnoreCase(aliaseName)) {
               return true;
            }
         }

         return false;
      }

      @Override
      public String getName() {
         return this.name();
      }
   }
}
