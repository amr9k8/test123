package com.adventnet.db.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DeploymentNotificationInfo;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.Vector;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.sql.DataSource;

public class CreateSchema {
   private Map<String, Vector<String>> create = new ConcurrentHashMap<>();
   private Map<String, Vector<String>> index = new ConcurrentHashMap<>();
   private Map<String, Vector<String>> fkConstraint = new ConcurrentHashMap<>();
   private Map<String, Vector<String>> pkConstraint = new ConcurrentHashMap<>();
   private Map<String, Vector<String>> ukConstraint = new ConcurrentHashMap<>();
   private Map<String, Vector<String>> sqls = new ConcurrentHashMap<>();
   private Map<String, String> moduleNameVsNameInConf = new ConcurrentHashMap<>();
   private static String server_home = AppResources.SERVER_HOME;
   private static final Logger LOGGER = Logger.getLogger(CreateSchema.class.getName());
   private Map<String, List<String>> moduleNameVsProcessedTable = new HashMap<>();

   public CreateSchema() {
   }

   public CreateSchema(DataSource dataSource) {
   }

   public void createDBObjects(DeploymentNotificationInfo md, String dbName, boolean ignoreQuotes) throws PersistenceException {
      this.createDBObjects(md, dbName, ignoreQuotes, true);
   }

   public void createDBObjects(DeploymentNotificationInfo md, String dbName, boolean ignoreQuotes, boolean createModuleTables) throws PersistenceException {
      String moduleName = md.getModuleName();

      try {
         LOGGER.log(Level.INFO, "Creating tables for the module {0}", moduleName);
         String schemaURL = null;
         URL url = null;
         if (dbName != null) {
            schemaURL = dbName + "/DatabaseSchema.conf";
            url = md.getResource(schemaURL);
         }

         if (url == null) {
            LOGGER.log(
               Level.INFO, "DatabaseSchema.conf is not found at conf/{0}. Going to use generic DatabaseSchema.conf present in the conf directory", dbName
            );
            schemaURL = "DatabaseSchema.conf";
            url = md.getResource(schemaURL);
         }

         if (url == null) {
            LOGGER.log(Level.INFO, "Generic DatabaseSchema.conf is also not found at conf.");
         } else {
            InputStream stream = url.openStream();
            this.createSchemas(true, ignoreQuotes, stream);
            stream.close();
         }

         if (createModuleTables) {
            this.createTables(moduleName);
         }
      } catch (PersistenceException var9) {
         LOGGER.log(Level.WARNING, var9.getMessage(), (Throwable)var9);
         throw var9;
      } catch (Exception var10) {
         LOGGER.log(Level.WARNING, var10.getMessage(), (Throwable)var10);
         throw new PersistenceException("Exception while creating tables :" + var10.getMessage(), var10);
      }
   }

   public void createSchemas(boolean createIndices, boolean ignoreQuotes, InputStream stream) throws PersistenceException, SQLException {
      this.create(createIndices, ignoreQuotes, stream);
      this.createFKConstraints();
   }

   public void create(boolean createIndices, boolean ignoreQuotes, InputStream stream) throws PersistenceException, SQLException {
      String useSchema = Configuration.getString("com.adventnet.persistence.useSchema", "true");
      if (Boolean.valueOf(useSchema)) {
         this.readDataBaseSchema(stream, ignoreQuotes);
         this.createTables();
         this.createIndices(createIndices);
         this.executeSQLS();

         for (String moduleName : this.pkConstraint.keySet()) {
            this.executeAllQueries(this.pkConstraint.get(moduleName));
         }

         for (String moduleName : this.ukConstraint.keySet()) {
            this.executeAllQueries(this.ukConstraint.get(moduleName));
         }
      } else {
         LOGGER.log(
            Level.INFO,
            "Since system property com.adventnet.persistence.useSchema is set to false, DatabaseSchema.conf is not used for creating schema objects"
         );
      }

      this.create = new ConcurrentHashMap<>();
      this.index = new ConcurrentHashMap<>();
      this.cleanup();
   }

   private void cleanup() {
      this.pkConstraint.clear();
      this.ukConstraint.clear();
      this.sqls.clear();
   }

   public void createFKConstraints() throws PersistenceException, SQLException {
      LOGGER.log(Level.FINER, "Going to create FK queries {0}", new Object[]{this.fkConstraint});

      for (String moduleName : this.fkConstraint.keySet()) {
         this.executeAllQueries(this.fkConstraint.get(moduleName));
      }

      this.fkConstraint.clear();
   }

   public void createSchemas(
      String moduleName, boolean createTables, boolean createTableConstraints, boolean createFKConstraints, Connection con, String schemaName
   ) throws PersistenceException, SQLException {
      if (createTables) {
         this.createTablesInModule(moduleName, con, schemaName);
      }

      if (createTableConstraints) {
         LOGGER.info("Going to execute Index queries");
         this.createIndexForTheGivenStatements(this.index.get(moduleName), con);
         LOGGER.info("Going to execute PK creation queries");
         this.executeAllQueries(this.pkConstraint.get(moduleName), con);
         LOGGER.info("Going to execute UK creation queries");
         this.executeAllQueries(this.ukConstraint.get(moduleName), con);
      }

      if (createFKConstraints) {
         LOGGER.info("Going to execute FK creation queries");
         this.executeAllQueries(this.fkConstraint.get(moduleName), con);
      }
   }

   public String readDataBaseSchema(String moduleName) throws IOException {
      return this.readDataBaseSchema(moduleName, PersistenceInitializer.getConfigurationValue("DBName"));
   }

   public String getModuleNameFromDataBaseSchemaConf(String moduleName) {
      return this.moduleNameVsNameInConf.get(moduleName);
   }

   public String readDataBaseSchema(String moduleName, String dbName) throws IOException {
      InputStream stream = null;
      String newModuleName = null;

      String var7;
      try {
         String fileName = server_home + "/conf/" + moduleName + "/" + dbName + "/DatabaseSchema.conf";
         File schemaFile = new File(fileName);
         if (!schemaFile.exists()) {
            LOGGER.info("DatabaseSchema.conf file not exist for module " + moduleName);
            return newModuleName;
         }

         LOGGER.info("Processing DatabaseSchema.conf for module " + moduleName);
         stream = new FileInputStream(schemaFile);
         newModuleName = this.readDataBaseSchema(stream, false);
         this.moduleNameVsNameInConf.put(moduleName, newModuleName);
         var7 = newModuleName;
      } finally {
         if (stream != null) {
            stream.close();
         }
      }

      return var7;
   }

   public int getTableCount(String moduleName) {
      return this.create.get(moduleName).size();
   }

   private String readDataBaseSchema(InputStream stream, boolean ignoreQuotes) {
      BufferedReader din = null;
      String line = null;
      String modules = null;

      try {
         din = new BufferedReader(new InputStreamReader(stream));

         while ((line = din.readLine()) != null) {
            line = line.trim();
            if (!line.equals("") && !line.startsWith("#") && line.startsWith("BeginModules")) {
               modules = line.substring(12, line.length()).trim();

               while (!(line = din.readLine()).startsWith("EndModules")) {
                  line = line.trim();
                  LOGGER.log(Level.FINEST, "Next line: {0}", line);
                  if (line.equals("BeginCreateSchema")) {
                     this.fillCreateTableEntries(din, modules, ignoreQuotes);
                  } else if (line.equals("BeginIndex")) {
                     this.fillQueries(din, modules, this.index, "EndIndex", ignoreQuotes);
                  } else if (line.equals("BeginSQL")) {
                     this.fillQueries(din, modules, this.sqls, "EndSQL", ignoreQuotes);
                  } else if (line.equals("BeginFK")) {
                     this.fillQueries(din, modules, this.fkConstraint, "EndFK", ignoreQuotes);
                  } else if (line.equals("BeginUK")) {
                     this.fillQueries(din, modules, this.ukConstraint, "EndUK", ignoreQuotes);
                  } else if (line.equals("BeginPK")) {
                     this.fillQueries(din, modules, this.pkConstraint, "EndPK", ignoreQuotes);
                  }
               }
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.WARNING, "FileReader Ioexception in reading DatabaseSchema.conf", (Throwable)var15);
      } finally {
         try {
            if (din != null) {
               din.reset();
            }

            if (din != null) {
               din.close();
            }
         } catch (Exception var14) {
         }
      }

      LOGGER.log(Level.FINEST, "All create table entries {0}", this.create);
      LOGGER.log(Level.FINEST, "All create index entries {0}", this.index);
      LOGGER.log(Level.FINEST, "All create pk entries {0}", this.pkConstraint);
      LOGGER.log(Level.FINEST, "All create fk entries {0}", this.fkConstraint);
      LOGGER.log(Level.FINEST, "All create uk entries {0}", this.ukConstraint);
      return modules;
   }

   private void fillCreateTableEntries(BufferedReader din, String modules, boolean ignoreQuotes) throws IOException {
      String str = "";
      String line = null;

      while (!(line = din.readLine().trim()).equals("EndCreateSchema")) {
         str = str + line + " ";
      }

      if (ignoreQuotes) {
         str = str.replace('"', ' ');
      }

      Vector<String> vec = this.create.get(modules);
      if (vec == null) {
         vec = new Vector<>();
      }

      vec.addElement(str);
      this.create.put(modules, vec);
   }

   private void fillQueries(BufferedReader din, String modules, Map<String, Vector<String>> queryMap, String closingAnnotation, boolean ignoreQuotes) throws IOException {
      String line = null;

      while (!(line = din.readLine().trim()).equals(closingAnnotation)) {
         if (ignoreQuotes) {
            line = line.replace('"', ' ');
         }

         line.trim();
         if (line.length() > 0) {
            Vector<String> vec = queryMap.get(modules);
            if (vec == null) {
               vec = new Vector<>();
            }

            vec.addElement(line);
            queryMap.put(modules, vec);
         }
      }
   }

   public void executeSQLS() throws PersistenceException {
      for (String key : this.sqls.keySet()) {
         this.executeSQLS(key);
      }
   }

   public void executeSQLS(String moduleName) throws PersistenceException {
      try {
         RelationalAPI relapi = RelationalAPI.getInstance();

         for (String query : this.sqls.get(moduleName)) {
            relapi.execute(query);
         }
      } catch (SQLException var6) {
         throw new PersistenceException(var6.getMessage(), var6);
      }
   }

   public void createTables(String moduleName) throws PersistenceException {
      this.createTables(null, moduleName);
   }

   public void createTables(String schemaName, String moduleName) throws PersistenceException {
      List tablesPresent = null;
      InputStream stream = null;

      try {
         String fileName = server_home + "/conf/" + moduleName + "/" + PersistenceInitializer.getConfigurationValue("DBName") + "/DatabaseSchema.conf";
         File schemaFile = new File(fileName);
         if (schemaFile.exists()) {
            try {
               stream = new FileInputStream(schemaFile);
               this.createSchemas(true, true, stream);
            } catch (Exception var19) {
               LOGGER.log(Level.SEVERE, "Exception while creating tables", (Throwable)var19);
            }
         }
      } finally {
         if (stream != null) {
            try {
               stream.close();
            } catch (Exception var16) {
               LOGGER.log(Level.SEVERE, "Exception while creating tables", (Throwable)var16);
            }
         }
      }

      DataDictionary dd = null;

      try {
         dd = MetaDataUtil.getDataDictionary(moduleName);
      } catch (MetaDataException var18) {
         String mess = "Exception occured while getting DataDictionary for the module " + moduleName;
         LOGGER.log(Level.FINER, mess, (Throwable)var18);
         throw new PersistenceException(mess, var18);
      }

      if (dd == null) {
         LOGGER.log(Level.SEVERE, "Table creation requested for unknown module {0}", moduleName);
         throw new PersistenceException("Table creation requested for unknown module or module which doesnot have datadictionary" + moduleName);
      } else {
         List tableDefns = dd.getTableDefinitions();
         RelationalAPI relapi = RelationalAPI.getInstance();

         try {
            relapi.createTables(schemaName, tableDefns, null);
         } catch (SQLException var17) {
            LOGGER.log(Level.WARNING, "Exception in creating table. ", (Throwable)var17);
            throw new PersistenceException("Exception in creating tables ", var17);
         }
      }
   }

   private void createTables() throws PersistenceException, SQLException {
      for (String moduleName : this.create.keySet()) {
         this.createTablesInModule(moduleName);
      }
   }

   private synchronized void setProcessedTableNames(String moduleName, String tableName) {
      List<String> list = this.moduleNameVsProcessedTable.get(moduleName);
      if (list == null) {
         list = new ArrayList<>();
      }

      list.add(tableName);
      this.moduleNameVsProcessedTable.put(moduleName, list);
   }

   public List<String> getSchemaConfCreatedTableNames(String moduleName) {
      return this.moduleNameVsProcessedTable.get(moduleName);
   }

   private void createTablesInModule(String moduleName) throws PersistenceException, SQLException {
      Connection con = null;

      try {
         con = RelationalAPI.getInstance().getConnection();
         this.createTablesInModule(moduleName, con, null);
      } finally {
         if (con != null) {
            con.close();
         }
      }
   }

   private void createTablesInModule(String moduleName, Connection conn, String schemaName) throws PersistenceException {
      Statement stmt = null;
      Vector<String> createStringVector = this.create.get(moduleName);
      if (createStringVector != null && createStringVector.size() > 0) {
         Set<String> tablesPresent = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

         try {
            tablesPresent.addAll(RelationalAPI.getInstance().getDBAdapter().getTables(conn, schemaName));
         } catch (SQLException var26) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while finding out the list of tables available in the database. Skipping table creation for the module {0} \n SQLException {1)",
               new Object[]{moduleName, var26}
            );
            return;
         }

         for (String createstring : createStringVector) {
            String prstmt = null;
            String schemaType = null;
            String tableName = null;

            try {
               int indexPointer = createstring.indexOf("(");
               if (indexPointer > 0) {
                  prstmt = createstring.substring(0, indexPointer);
               }

               try {
                  if (prstmt != null) {
                     prstmt = prstmt.trim();
                     Pattern pattern = Pattern.compile("(create\\s*table)(.*)", 2);
                     Matcher matcher = pattern.matcher(prstmt);
                     if (matcher.matches()) {
                        schemaType = "table";
                        tableName = matcher.group(2).trim();
                     }
                  }
               } catch (Exception var25) {
                  LOGGER.log(Level.FINE, "Exception occured while parsing string{0}", new Object[]{var25.getMessage()});
                  LOGGER.log(Level.FINE, "", (Throwable)var25);
               }

               if (tableName != null) {
                  this.setProcessedTableNames(moduleName, tableName);
               }

               if (tableName != null && tablesPresent.contains(tableName)) {
                  LOGGER.log(Level.FINE, "Table {0} already exists", tableName);
               } else if (createstring != null) {
                  LOGGER.log(Level.FINEST, "Processing {0} {1}", new String[]{schemaType, tableName});
                  List<String> relatedTables = new ArrayList<>();
                  if (tableName != null) {
                     relatedTables = this.getRelatedTables(tableName);
                  }

                  LOGGER.log(Level.FINEST, "Creating {0} {1}", new String[]{schemaType, tableName});
                  LOGGER.log(Level.FINEST, "Related tables are {0}", relatedTables);
                  stmt = conn.createStatement();
                  stmt.execute(createstring);
                  LOGGER.log(Level.INFO, "Created{0}", createstring);
               }
            } catch (SQLException var27) {
               String mess = var27.getMessage();
               mess = mess.toLowerCase();
               int ecode = var27.getErrorCode();
               LOGGER.log(Level.FINE, "Message :{0} Error Code :{1}", new Object[]{mess, new Integer(ecode)});
               LOGGER.log(Level.FINE, "", (Throwable)var27);
               if (ecode != 955 && ecode != 2714) {
                  LOGGER.log(Level.WARNING, "Exception in creating table ");
                  LOGGER.log(Level.WARNING, "Statement being executed was :{0}", createstring);
                  LOGGER.log(Level.WARNING, mess, (Throwable)var27);
                  throw new PersistenceException("Exception in creating table Statement being executed was :" + createstring, var27);
               }

               LOGGER.log(Level.INFO, "Database object {0} already exists", schemaName);
            } finally {
               if (stmt != null) {
                  try {
                     stmt.close();
                  } catch (SQLException var24) {
                     var24.printStackTrace();
                  }
               }
            }
         }
      }
   }

   private List<String> getRelatedTables(String tableName) throws PersistenceException {
      List<String> relatedTables = null;
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var8) {
         LOGGER.log(Level.WARNING, "Exception occured while getting table definition for {0}. Ignoring the exception.{1}", new Object[]{tableName, var8});
      }

      if (td != null) {
         relatedTables = new ArrayList<>();
         List<ForeignKeyDefinition> fkList = td.getForeignKeyList();
         if (fkList != null) {
            for (ForeignKeyDefinition fk : fkList) {
               String masterTable = fk.getMasterTableName();
               if (!tableName.equals(masterTable) && !relatedTables.contains(masterTable)) {
                  relatedTables.add(masterTable);
               }
            }
         }
      }

      return relatedTables;
   }

   private void createIndices(boolean createIndices) throws PersistenceException, SQLException {
      if (createIndices) {
         Set<String> keySet = this.index.keySet();
         Connection con = null;

         try {
            con = RelationalAPI.getInstance().getConnection();

            for (String modulename : keySet) {
               Vector<String> createIndexVector = this.index.get(modulename);
               if (createIndexVector != null && createIndexVector.size() > 0) {
                  this.createIndexForTheGivenStatements(createIndexVector, con);
               }
            }
         } finally {
            if (con != null) {
               con.close();
            }
         }
      }
   }

   private void createIndexForTheGivenStatements(Vector createIndexVector, Connection con) throws PersistenceException {
      if (createIndexVector != null) {
         String[] errorMessages = new String[]{"already", "duplicate", "unique"};
         String indexstring = "";
         Statement stmt = null;

         try {
            Enumeration indexStringEnu = createIndexVector.elements();

            while (indexStringEnu.hasMoreElements()) {
               indexstring = (String)indexStringEnu.nextElement();

               try {
                  stmt = con.createStatement();
                  stmt.executeUpdate(indexstring);
               } catch (SQLException var17) {
                  String mess = var17.getMessage();
                  mess = mess.toLowerCase();
                  int ecode = var17.getErrorCode();
                  if (mess.indexOf(errorMessages[0]) >= 0 || mess.indexOf(errorMessages[1]) >= 0 || mess.indexOf(errorMessages[2]) >= 0) {
                     break;
                  }

                  if (ecode != 955 && ecode != 1408 && ecode != 1913) {
                     LOGGER.log(Level.WARNING, "Exception while creating database table index.Unable to create index as specified by {0}", indexstring);
                     LOGGER.log(Level.WARNING, var17.getMessage(), (Throwable)var17);
                     throw new PersistenceException(
                        "Exception while creating database table index.Unable to create index as specified by " + indexstring, var17
                     );
                  }

                  LOGGER.log(Level.INFO, "Found ecode : {0}", ecode);
               }
            }
         } finally {
            try {
               if (stmt != null) {
                  stmt.close();
               }
            } catch (Exception var16) {
               LOGGER.log(Level.INFO, "Exception occurred while closing connection/statement - {0}", (Throwable)var16);
            }
         }
      }
   }

   private boolean isErrorMessageInList(String mess) {
      String[] errorMessages = new String[]{"already", "duplicate", "unique", "conflicts"};

      for (int i = 0; i < errorMessages.length; i++) {
         if (mess.indexOf(errorMessages[i]) != -1) {
            return true;
         }
      }

      return false;
   }

   private void executeAllQueries(Vector<String> queriesToBeExecuted) throws PersistenceException, SQLException {
      Connection con = null;

      try {
         con = RelationalAPI.getInstance().getConnection();
         this.executeAllQueries(queriesToBeExecuted, con);
      } finally {
         if (con != null) {
            con.close();
         }
      }
   }

   private void executeAllQueries(Vector<String> queriesToBeExecuted, Connection con) throws PersistenceException, SQLException {
      if (queriesToBeExecuted != null) {
         Statement stmt = null;

         try {
            stmt = con.createStatement();

            for (String query : queriesToBeExecuted) {
               try {
                  LOGGER.log(Level.INFO, "Query executed:: " + query);
                  stmt.executeUpdate(query);
               } catch (SQLException var14) {
                  throw new PersistenceException("Exception while executing query :::  " + query, var14);
               }
            }
         } finally {
            try {
               if (stmt != null) {
                  stmt.close();
               }
            } catch (Exception var13) {
               var13.printStackTrace();
            }
         }
      }
   }
}
