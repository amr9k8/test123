package com.adventnet.ds;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.ds.adapter.DataSourceAdapter;
import com.adventnet.ds.adapter.DataSourceException;
import com.adventnet.ds.adapter.MDSContext;
import com.adventnet.ds.adapter.MDSDataSet;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.zoho.mickey.datasource.AdditionalDataSourceHandler;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class DataSourceManager {
   private static DataSourceManager dsManager = null;
   private static Hashtable dsVsHandler = new Hashtable();
   private static Hashtable dsVsDo = new Hashtable();
   private static Hashtable<String, DataSourcePlugIn> dsNameVsPlugIn = new Hashtable<>();
   private static final Logger LOGGER = Logger.getLogger(DataSourceManager.class.getName());
   private static ConcurrentHashMap<String, NamedDataSource> namedDSMap = new ConcurrentHashMap<>();
   private static List<AdditionalDataSourceHandler> dsHandlers = null;
   private static List<String> dsTypes = new ArrayList<>();

   private DataSourceManager() {
   }

   public static DataSourceManager getInstance() {
      if (dsManager == null) {
         dsManager = new DataSourceManager();
      }

      return dsManager;
   }

   public DataSet executeQuery(MDSContext context, SelectQuery query) throws DataSourceException {
      return this.executeQuery(context, query, null);
   }

   public DataSet executeQuery(MDSContext context, SelectQuery query, List dataSources) throws DataSourceException {
      try {
         List tables = null;
         if (dataSources == null) {
            tables = query.getTableList();
            dataSources = this.getDataSources(tables);
         }

         Hashtable adapterMaps = this.getAdapterMaps(dataSources);
         LOGGER.log(Level.FINER, "Tables are {0} datasources {1}  adapterMaps {2}", new Object[]{dataSources, adapterMaps});
         return new MDSDataSet(context, query, adapterMaps);
      } catch (SQLException var6) {
         throw new DataSourceException(var6.getMessage());
      }
   }

   private List getDataSources(List tables) throws DataSourceException {
      DataObject tableDSDo = null;

      try {
         tableDSDo = DataAccess.get("TableDSMap", (Criteria)null);
      } catch (DataAccessException var11) {
         throw new DataSourceException(var11.getMessage());
      }

      int size = tableDSDo.size("TableDSMap");
      if (size == -1) {
         ArrayList retList = new ArrayList();
         retList.add("default");
         return retList;
      } else {
         ArrayList retDataSources = new ArrayList();
         HashMap tabDSMap = this.getHashMapFromDo(tableDSDo);
         int tabSize = tables.size();

         for (int i = 0; i < tabSize; i++) {
            Table tab = (Table)tables.get(i);
            List dataSources = (List)tabDSMap.get(tab.getTableName());
            if (dataSources != null && dataSources.size() > 0) {
               if (retDataSources.size() == 0) {
                  retDataSources.addAll(dataSources);
               } else {
                  boolean allExist = this.doesAllExist(retDataSources, dataSources);
                  if (!allExist) {
                     throw new DataSourceException("Tables mentioned in SelectQuery are present in conflicting DataSources. This is not supported.");
                  }
               }
            }
         }

         return retDataSources;
      }
   }

   private boolean doesAllExist(List startUp, List current) {
      if (startUp.size() != current.size()) {
         return false;
      } else {
         int size = current.size();

         for (int i = 0; i < size; i++) {
            String dataSource = (String)current.get(i);
            if (!startUp.contains(dataSource)) {
               return false;
            }
         }

         return true;
      }
   }

   private HashMap getHashMapFromDo(DataObject tabDsDo) {
      HashMap map = new HashMap();

      try {
         Iterator dsIt = tabDsDo.getRows("TableDSMap");

         while (dsIt.hasNext()) {
            Row row = (Row)dsIt.next();
            String tableName = (String)row.get("TABLENAME");
            String dsName = (String)row.get("DSNAME");
            List dataSources = (List)map.get(tableName);
            if (dataSources == null) {
               dataSources = new ArrayList();
            }

            dataSources.add(dsName);
            map.put(tableName, dataSources);
         }
      } catch (DataAccessException var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting hashmap", (Throwable)var8);
      }

      return map;
   }

   private Hashtable getAdapterMaps(List dataSources) {
      Hashtable hash = new Hashtable();
      int dsSize = dataSources.size();
      LOGGER.log(Level.FINE, "List of DataSources are {0}", dataSources);

      for (int i = 0; i < dsSize; i++) {
         String dsName = (String)dataSources.get(i);
         if (isDataSourceActive(dsName)) {
            DataSourceAdapter adapter = getDSAdapter(dsName);
            LOGGER.log(Level.FINE, "Adapter for {0} is --> {1}", new Object[]{dsName, adapter});
            hash.put(dsName, adapter);
         }
      }

      return hash;
   }

   public DataSet executeQuery(UnionQuery query) throws DataSourceException {
      return this.executeQuery(query, null);
   }

   public DataSet executeQuery(UnionQuery query, List dataSources) throws DataSourceException {
      try {
         Hashtable adapterMaps = this.getAdapterMaps(dataSources);
         return new MDSDataSet(query, adapterMaps);
      } catch (SQLException var4) {
         throw new DataSourceException(var4.getMessage());
      }
   }

   public static MDSContext getContext() throws DataSourceException {
      return getContextFromAdapaters(null);
   }

   private static MDSContext getContextFromAdapaters(List dataSources) throws DataSourceException {
      MDSContext context = new MDSContext();

      for (String dsName : dsVsHandler.keySet()) {
         if (!dsName.equalsIgnoreCase("RelationalAPI") && isDataSourceActive(dsName)) {
            DataSourceAdapter adapter = (DataSourceAdapter)dsVsHandler.get(dsName);
            adapter.initForExecution(context);
         }
      }

      return context;
   }

   public static void cleanUp(MDSContext context) throws DataSourceException {
      for (String dsName : dsVsHandler.keySet()) {
         if (!dsName.equals("RelationalAPI") && isDataSourceActive(dsName)) {
            DataSourceAdapter adapter = (DataSourceAdapter)dsVsHandler.get(dsName);
            LOGGER.log(Level.FINE, "Going to invoke cleanup if context is not null ::  dsName :: [{0}]    context :: [{1}]", new Object[]{dsName, context});
            if (context != null) {
               adapter.cleanUp(context);
            }
         }
      }
   }

   public DataObject getDataSourceInfo(String dsName) {
      DataObject dsDo = (DataObject)dsVsDo.get(dsName);
      if (dsDo == null) {
         getDSAdapter(dsName);
      }

      return (DataObject)dsVsDo.get(dsName);
   }

   public static void removeDataSource(String dsName) throws Exception {
      dsVsHandler.remove(dsName);
      namedDSMap.remove(dsName);
      dsNameVsPlugIn.remove(dsName);
   }

   public static void addTableDSMapping(DataObject tdsDo) {
      try {
         DataAccess.add(tdsDo);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while adding table", (Throwable)var2);
      }
   }

   public static DataSourceAdapter getDSAdapter(String dsName) {
      return (DataSourceAdapter)dsVsHandler.get(dsName);
   }

   public static DataSource getDataSource(String dsName) {
      return namedDSMap.get(dsName);
   }

   /** @deprecated */
   public static void addDataSource(String dsName, DataSource ds, DataSourceAdapter dsAdapter, DataSourcePlugIn plugIn) {
      if (!dsName.equals("RelationalAPI") && !dsName.equals("default")) {
         try (Connection c = ds.getConnection()) {
            updateDSStatus(dsName, true);
         } catch (Exception var19) {
            try {
               updateDSStatus(dsName, false);
            } catch (DataAccessException var15) {
               LOGGER.log(Level.SEVERE, "Exception while adding datasource", (Throwable)var15);
            }

            throw new IllegalArgumentException("Invalid parameters specified for datasource");
         }
      }

      NamedDataSource namedDS = new NamedDataSource(dsName, ds);
      namedDSMap.put(dsName, namedDS);
      dsVsHandler.put(dsName, dsAdapter);
      dsNameVsPlugIn.put(dsName, plugIn);
   }

   public static boolean addDataSource(DataObject addedDataSourceDO) throws Exception {
      if (PersistenceInitializer.onSAS()) {
         Row dsRow = addedDataSourceDO.getRow("DataSource");
         Properties props = PersistenceInitializer.getDBProps(addedDataSourceDO);
         DataSource dataSource = PersistenceInitializer.createDataSource(props);
         DBAdapter dbAdapter = PersistenceInitializer.createDBAdapter(props);
         String dsName = (String)dsRow.get(2);
         boolean isActive = (Boolean)dsRow.get("ISACTIVE");

         try (Connection c = dataSource.getConnection()) {
            if (!isActive) {
               isActive = true;
               updateDSStatus(dsName, true);
            }
         } catch (Exception var20) {
            LOGGER.fine("[WARNING] Invalid parameters specified for datasource " + dsRow.get("DSNAME"));
            if (isActive) {
               isActive = false;
               updateDSStatus(dsName, false);
            }

            return isActive;
         }

         NamedDataSource namedDS = new NamedDataSource(dsName, dataSource);
         namedDSMap.put(dsName, namedDS);
         dsVsHandler.put(dsName, dbAdapter);
         dbAdapter.initialize(props);
         return isActive;
      } else {
         Properties props = PersistenceInitializer.getDBProps(addedDataSourceDO);
         return addDataSource(props);
      }
   }

   public static boolean addDataSource(Properties props) throws Exception {
      DBAdapter dbAdapter = PersistenceInitializer.createDBAdapter(props);
      if (props.getProperty("exceptionsorterclassname") == null) {
         props.setProperty("exceptionsorterclassname", dbAdapter.getDBSpecificExceptionSorterName());
      }

      Map map = dbAdapter.splitConnectionURL(props.getProperty("url"));
      props.setProperty("host", (String)map.get("Server"));
      DataSourcePlugIn dsPlugin = null;
      if (props.getProperty("DSPlugIn") != null) {
         dsPlugin = PersistenceInitializer.createDataSourcePlugIn(props.getProperty("DSPlugIn"), props);
      } else {
         dsPlugin = PersistenceInitializer.createDataSourcePlugIn(props);
      }

      DataSource dataSource = dsPlugin.getDataSource();
      String dsName = props.getProperty("DSName");
      boolean isActive = Boolean.getBoolean(props.getProperty("isactive"));

      try {
         Connection c = null;

         try {
            c = dataSource.getConnection();
            dsNameVsPlugIn.put(dsName, dsPlugin);
            NamedDataSource namedDS = new NamedDataSource(dsName, dataSource);
            namedDSMap.put(dsName, namedDS);
            dsVsHandler.put(dsName, dbAdapter);
            dsNameVsPlugIn.put(dsName, dsPlugin);
            dbAdapter.initialize(props);
            dbAdapter.validateVersion(c);
            dbAdapter.prepareDatabase(c);
         } finally {
            if (c != null) {
               c.close();
            }
         }

         if (!isActive) {
            updateDSStatus(dsName, true);
            isActive = true;
         }
      } catch (UnsupportedOperationException | IllegalArgumentException var14) {
         throw var14;
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
         LOGGER.log(Level.WARNING, " Invalid parameters specified for datasource {0}", props.getProperty("DSName"));
         if (isActive) {
            isActive = false;
            updateDSStatus(dsName, false);
         }
      }

      return isActive;
   }

   public static void updateDSStatus(String dsName, boolean isActive) throws DataAccessException {
      UpdateQuery updateQuery = new UpdateQueryImpl("DataSource");
      updateQuery.setUpdateColumn("ISACTIVE", new Boolean(isActive));
      updateQuery.setCriteria(new Criteria(Column.getColumn("DataSource", "DSNAME"), dsName, 0));
      DataAccess.update(updateQuery);
   }

   public static boolean isDataSourceActive(String dsName) {
      return isDataSourceActive(dsName, true);
   }

   private static boolean isDataSourceActive(String dsName, boolean checkAfterFlush) {
      DataSource ds = namedDSMap.get(dsName);
      boolean returnValue = false;
      Connection c = null;

      try {
         c = ds.getConnection();
         DBAdapter dbadapter = (DBAdapter)dsVsHandler.get(dsName);
         returnValue = dbadapter.isActive(c);
      } catch (Exception var16) {
         returnValue = false;
      } finally {
         if (c != null) {
            try {
               c.close();
            } catch (Exception var14) {
               var14.printStackTrace();
            }
         }

         LOGGER.log(Level.FINE, "isDataSourceActive :: Returning [{0}] for dsName [{1}]", new Object[]{returnValue, dsName});
      }

      if (!returnValue) {
         DataSourcePlugIn dsPlugin = dsNameVsPlugIn.get(dsName);

         try {
            dsPlugin.flush();
            if (checkAfterFlush) {
               returnValue = isDataSourceActive(dsName, false);
            }
         } catch (Exception var15) {
            var15.printStackTrace();
         }
      }

      return returnValue;
   }

   public static void flushDataSource(String dsName) throws Exception {
      DataSourcePlugIn dsPlugin = dsNameVsPlugIn.get(dsName);
      if (dsPlugin != null) {
         dsPlugin.flush();
      } else {
         LOGGER.severe("Flush datasource has been called for unknown datasource: " + dsName);
      }
   }

   public static boolean reinitDataSource(String dsName) throws Exception {
      boolean isActive = false;
      Properties dsProps = null;
      String plugInClassName = null;
      if (dsName.equalsIgnoreCase("default")) {
         throw new IllegalArgumentException("default datasource cannot be reinitialized.");
      } else {
         if (namedDSMap.get(dsName) != null) {
            flushDataSource(dsName);
            dsProps = dsNameVsPlugIn.get(dsName).getInitProperties();
            plugInClassName = dsNameVsPlugIn.get(dsName).getClass().getName();
            removeDataSource(dsName);
         }

         DataObject mdsDO = DataAccess.getForPersonality("DataSource", new Criteria(Column.getColumn("DataSource", "DSNAME"), dsName, 0));
         if (mdsDO != null && !mdsDO.isEmpty()) {
            isActive = addDataSource(mdsDO);
         } else if (dsProps != null && dsProps.getProperty("DSName") != null) {
            addAdditionalDataSource(dsProps.getProperty("DSType"), dsProps.getProperty("DSName"), dsProps, plugInClassName);
            return true;
         }

         return isActive;
      }
   }

   public static boolean addAdditionalDataSources(String dsType, Properties dbProps, String plugInClassName) throws Exception {
      if (!isDataSourceTypeDefined(dsType)) {
         LOGGER.log(Level.SEVERE, "The given " + dsType + " is not defined in the system. Hence the datasources can not be added.");
         return false;
      } else {
         String dsNames = dbProps.getProperty(dsType + ".datasources");
         if (dsNames == null) {
            return false;
         } else {
            List<String> dsNameList = new ArrayList<>();

            for (String dsName : dsNames.split(",")) {
               if (!dsNameList.contains(dsName)) {
                  dsNameList.add(dsName.trim());
               }
            }

            Properties additionalDataSourceProps = PersistenceInitializer.getConfigurationProps("AdditionalDataSources");

            for (String dsNamex : dsNameList) {
               String dsPlugIn = additionalDataSourceProps != null && additionalDataSourceProps.getProperty(dsNamex) != null
                  ? additionalDataSourceProps.getProperty(dsNamex)
                  : plugInClassName;
               addAdditionalDataSource(dsType, dsNamex, dbProps, dsPlugIn);
            }

            return true;
         }
      }
   }

   public static boolean addAdditionalDataSource(String dsType, String dsName, Properties dsProps, String plugInClassName) throws Exception {
      if (!isDataSourceTypeDefined(dsType)) {
         LOGGER.log(Level.SEVERE, "The given " + dsType + " is not defined in the system. Hence the datasources can not be added.");
         return false;
      } else {
         Properties clonedProps = new Properties();
         clonedProps.putAll(dsProps);
         clonedProps.setProperty("DSName", dsName);
         clonedProps.setProperty("DSType", dsType);
         DataSourcePlugIn plugIn = PersistenceInitializer.createDataSourcePlugIn(plugInClassName, clonedProps);
         NamedDataSource namedDS = new NamedDataSource(dsName, plugIn.getDataSource());
         namedDSMap.put(dsName, namedDS);
         dsNameVsPlugIn.put(dsName, plugIn);
         dsVsHandler.put(dsName, dsVsHandler.get("default"));

         for (AdditionalDataSourceHandler handler : getAdditionalDataSourceHandlers()) {
            handler.addAdditionalDataSource(dsType, namedDS);
         }

         return true;
      }
   }

   public static List<DataSource> getDataSources(String dsType) {
      List<DataSource> namedDSList = new ArrayList<>();
      String type = null;

      for (String key : namedDSMap.keySet()) {
         try {
            type = dsNameVsPlugIn.get(key).getInitProperties().getProperty("DSType");
            if (type != null && dsType.equals(type)) {
               namedDSList.add(namedDSMap.get(key));
            }
         } catch (Exception var6) {
            var6.printStackTrace();
         }
      }

      return namedDSList;
   }

   public static List<AdditionalDataSourceHandler> getAdditionalDataSourceHandlers() {
      if (dsHandlers == null) {
         try {
            initAdditionalDataSourceHandlers();
         } catch (Exception var1) {
            throw new RuntimeException("Exception while initializing the DataSource handlers. ", var1);
         }
      }

      return dsHandlers;
   }

   public static void initAdditionalDataSourceHandlers() throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      Properties additionalDataSourceHandlers = PersistenceInitializer.getProps("AdditionalDataSourceHandlers");
      dsHandlers = new ArrayList<>();
      if (additionalDataSourceHandlers != null) {
         AdditionalDataSourceHandler handler = null;

         for (String key : additionalDataSourceHandlers.stringPropertyNames()) {
            handler = (AdditionalDataSourceHandler)Thread.currentThread()
               .getContextClassLoader()
               .loadClass(additionalDataSourceHandlers.getProperty(key))
               .newInstance();
            dsHandlers.add(handler);
         }
      }
   }

   public static void initializeDSTypes(Properties dbProps) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      String types = dbProps.getProperty("dstypes");
      if (types != null) {
         for (String dsType : types.split(",")) {
            if (!dsTypes.contains(dsType)) {
               dsTypes.add(dsType.trim());
            }
         }
      } else {
         LOGGER.log(Level.INFO, "No additional datasources are defined.");
      }
   }

   public static boolean isDataSourceTypeDefined(String type) {
      return dsTypes.contains(type);
   }

   public static void flushAllDataSources(String dsTypeName) throws Exception {
      for (DataSource ds : getDataSources(dsTypeName)) {
         flushDataSource(((NamedDataSource)ds).getDsName());
      }
   }

   protected static DataSourcePlugIn getDataSourcePlugIn(String dsName) {
      return dsNameVsPlugIn.get(dsName);
   }

   public static void abortDataSource(String dsName) throws Exception {
      DataSourcePlugIn dsPlugin = dsNameVsPlugIn.get(dsName);
      if (dsPlugin != null) {
         dsPlugin.abortAllConnections(true);
      } else {
         LOGGER.severe("Flush datasource has been called for unknown datasource: " + dsName);
      }
   }

   public static void abortAllDataSources(String dsTypeName) throws Exception {
      for (DataSource ds : getDataSources(dsTypeName)) {
         abortDataSource(((NamedDataSource)ds).getDsName());
      }
   }

   public static void destroyDataSource(String dsName, boolean forceDestroy) throws Exception {
      DataSourcePlugIn dsPlugin = dsNameVsPlugIn.get(dsName);
      if (dsPlugin != null) {
         dsPlugin.destroy(forceDestroy);
      } else {
         LOGGER.severe("Flush datasource has been called for unknown datasource: " + dsName);
      }

      removeDataSource(dsName);
   }

   public static void destroyAllDataSources(String dsTypeName, boolean forceDestroy) throws Exception {
      for (DataSource ds : getDataSources(dsTypeName)) {
         destroyDataSource(((NamedDataSource)ds).getDsName(), forceDestroy);
      }
   }
}
