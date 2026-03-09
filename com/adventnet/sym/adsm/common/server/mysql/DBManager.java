package com.adventnet.sym.adsm.common.server.mysql;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.DataSourcePlugIn;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import javax.sql.DataSource;
import org.json.JSONObject;

public class DBManager {
   public static String servers = "{ MYSQL : { URL : \"jdbc:mysql://localhost:port/dbName\", ADAPTER : \"com.adventnet.db.adapter.mysql.MysqlDBAdapter\", GENERATOR : \"com.adventnet.db.adapter.mysql.MysqlSQLGenerator\", DRIVER :\"org.gjt.mm.mysql.Driver\"}, MSSQL : { URL : \"jdbc:sqlserver://localhost:port;DatabaseName=dbName\", ADAPTER : \"com.adventnet.db.adapter.mssql.MssqlDBAdapter\", GENERATOR : \"com.adventnet.db.adapter.mssql.MssqlSQLGenerator\", DRIVER : \"com.microsoft.sqlserver.jdbc.SQLServerDriver\"}, ORACLE : { URL : \"jdbc:oracle:thin:@localhost:port:dbName\", ADAPTER : \"com.manageengine.ads.fw.db.adapter.oracle.ADSOracleDBAdapter\", GENERATOR : \"com.manageengine.ads.fw.db.adapter.oracle.ADSOracleSQLGenerator\", DRIVER :\"oracle.jdbc.driver.OracleDriver\"}, PGSQL : { URL : \"jdbc:postgresql://localhost:port/dbName\", ADAPTER : \"com.manageengine.adssp.server.db.adapter.ADSSPPostgresDBAdapter\", GENERATOR : \"com.adventnet.db.adapter.postgres.PostgresSQLGenerator\", DRIVER :\"org.postgresql.Driver\"}}";
   private static Hashtable dsVsHandler = new Hashtable();
   private static Hashtable dsVsDataSource = new Hashtable();

   public static Hashtable addDataSource(Hashtable dbConProps) throws Exception {
      Hashtable hash = new Hashtable();
      String dsName = (String)dbConProps.get("DSNAME");
      String id = getDSProp(dsName, "DSNAME", "DSID");
      Long dsId = id != null ? new Long(id) : null;
      String url = "";
      String errorMessage = "adssp.configuration.admin_tools.ext_dat_source.dbsource_con_refused";
      if (dsId == null) {
         boolean result = false;

         try {
            DataObject dsDo = CommonUtil.getPersistence().constructDataObject();
            Row dsRow = new Row("DataSource");
            Row adapRow = new Row("DBAdapter");
            Row conRow = new Row("DBConnector");
            setRows(dbConProps, dsRow, adapRow, conRow);
            url = (String)adapRow.get(4);
            dsDo.addRow(adapRow);
            dsDo.addRow(dsRow);
            dsDo.addRow(conRow);
            DataObject dob = CommonUtil.getPersistence().add(dsDo);
            dsId = new Long(getDSProp(dsName, "DSNAME", "DSID"));
            Properties props = PersistenceInitializer.getDBProps(dob);
            result = addDataSource(props);
         } catch (Exception var52) {
            var52.printStackTrace();
         } finally {
            if (!result) {
               Connection conn = null;

               try {
                  conn = DriverManager.getConnection(url, (String)dbConProps.get("USERNAME"), (String)dbConProps.get("PASSWORD"));
               } catch (Exception var53) {
                  var53.printStackTrace();
                  if (var53.getMessage().toLowerCase().indexOf("unable to find valid certification path") > 0) {
                     errorMessage = "adssp.configuration.admin_tools.ext_dat_source_mssql_cert_invalid.dbsource_con_refused";
                  }
               } finally {
                  if (conn != null && !conn.isClosed()) {
                     conn.close();
                  }
               }

               deleteDataSource(dsId.toString());
               throw new Exception(errorMessage);
            }
         }

         hash.put("DSID", dsId);
         hash.put("DSNAME", dsName);
         return hash;
      } else {
         throw new Exception("adssp.configuration.admin_tools.ext_dat_source.dbsource_already_con_exist");
      }
   }

   public static Hashtable updateDataSource(Hashtable dbConProps) throws Exception {
      return updateDataSource(dbConProps, null);
   }

   public static Hashtable updateDataSource(Hashtable dbConProps, DataObject dsDo) throws Exception {
      Hashtable hash = new Hashtable();
      String dsName = (String)dbConProps.get("DSNAME");
      Long dsId = new Long((String)dbConProps.get("DSID"));
      String errorMessage = "adssp.configuration.admin_tools.ext_dat_source.dbsource_con_refused";
      boolean result = false;
      String url = "";

      try {
         if (dsDo == null) {
            SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("DataSource"));
            sq.setCriteria(new Criteria(Column.getColumn("DataSource", "DSID"), dsId, 0));
            sq.addJoin(new Join(Table.getTable("DataSource"), Table.getTable("DBAdapter"), new String[]{"DSID"}, new String[]{"DSID"}, 1));
            sq.addJoin(new Join(Table.getTable("DataSource"), Table.getTable("DBConnector"), new String[]{"DSID"}, new String[]{"DSID"}, 1));
            sq.addSelectColumn(Column.getColumn("DataSource", "*"));
            sq.addSelectColumn(Column.getColumn("DBConnector", "*"));
            sq.addSelectColumn(Column.getColumn("DBAdapter", "*"));
            dsDo = CommonUtil.getPersistence().get(sq);
         }

         if (!dsDo.isEmpty()) {
            Row dsRow = dsDo.getRow("DataSource");
            Row adapRow = dsDo.getRow("DBAdapter");
            Row conRow = dsDo.getRow("DBConnector");
            setRows(dbConProps, dsRow, adapRow, conRow);
            url = (String)adapRow.get(4);
            dsDo.updateRow(dsRow);
            dsDo.updateRow(adapRow);
            dsDo.updateRow(conRow);
            Properties props = PersistenceInitializer.getDBProps(dsDo);
            DataSourceManager.removeDataSource(dsName);
            if (result = addDataSource(props)) {
               CommonUtil.getPersistence().update(dsDo);
            }
         }
      } catch (Exception var50) {
         var50.printStackTrace();
      } finally {
         if (!result) {
            Connection conn = null;

            try {
               conn = DriverManager.getConnection(url, (String)dbConProps.get("USERNAME"), (String)dbConProps.get("PASSWORD"));
            } catch (Exception var51) {
               var51.printStackTrace();
               if (var51.getMessage().toLowerCase().indexOf("unable to find valid certification path") > 0) {
                  errorMessage = "adssp.configuration.admin_tools.ext_dat_source_mssql_cert_invalid.dbsource_con_refused";
               }
            } finally {
               if (conn != null && !conn.isClosed()) {
                  conn.close();
               }
            }

            throw new Exception(errorMessage);
         }
      }

      dsId = new Long(getDSProp(dsName, "DSNAME", "DSID"));
      hash.put("DSID", dsId);
      hash.put("DSNAME", dsName);
      return hash;
   }

   public static void setRows(Hashtable dbConProps, Row dsRow, Row adapRow, Row conRow) throws Exception {
      String dsName = (String)dbConProps.get("DSNAME");
      String hostName = (String)dbConProps.get("HOSTNAME");
      String dbName = (String)dbConProps.get("DBNAME");
      String port = (String)dbConProps.get("PORT");
      String dbServer = (String)dbConProps.get("DBSERVER");
      String userName = (String)dbConProps.get("USERNAME");
      String password = (String)dbConProps.get("PASSWORD");
      String domain = (String)dbConProps.get("DOMAINNAME");
      String ssl = (String)dbConProps.get("SSL_CONNECTION");
      JSONObject serverProps = new JSONObject(new JSONObject(servers).optString(dbServer, null));
      String url = serverProps.optString("URL", null);
      String adapter = serverProps.optString("ADAPTER", null);
      String generator = serverProps.optString("GENERATOR", null);
      String driver = serverProps.optString("DRIVER", null);
      url = getURL(url, dbName, dbConProps);
      if (dbServer.equals("MSSQL") && ssl.equalsIgnoreCase("true")) {
         url = url + ";encrypt=true";
      }

      dsRow.set(2, dsName);
      dsRow.set("ADAPTERCLASS", adapter);
      adapRow.set(1, dsRow.get("DSID"));
      adapRow.set(2, generator);
      adapRow.set(3, driver);
      adapRow.set(4, url);
      adapRow.set(5, userName);
      adapRow.set(6, password);
      conRow.set("DSID", dsRow.get("DSID"));
      conRow.set("HOSTNAME", hostName);
      conRow.set("PORT", port);
      conRow.set("DBSERVER", dbServer);
      conRow.set("DBNAME", dbName);
      conRow.set("DOMAINNAME", domain);
   }

   public static void deleteDataSource(String dsId) {
      try {
         String dsName = getDSProp(dsId, "DSID", "DSNAME");
         DataSourceManager.removeDataSource(dsId);
         dsVsDataSource.remove(dsName);
         dsVsHandler.remove(dsName);
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("DataSource", "DSID"), dsId, 0));
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static DBManagerObject getConnectionObject(String dsName) {
      DataSource ds = DataSourceManager.getDataSource(dsName);
      DBAdapter dbadapter = (DBAdapter)DataSourceManager.getDSAdapter(dsName);
      if (ds == null || dbadapter == null) {
         ds = (DataSource)dsVsDataSource.get(dsName);
         dbadapter = (DBAdapter)dsVsHandler.get(dsName);
      }

      return new DBManagerObject(dbadapter, ds);
   }

   private static String getURL(String url, String dbName, Hashtable dbConProps) {
      String hostName = (String)dbConProps.get("HOSTNAME");
      String port = (String)dbConProps.get("PORT");
      String dbServer = (String)dbConProps.get("DBSERVER");
      String domain = (String)dbConProps.get("DOMAINNAME");
      String auType = (String)dbConProps.get("AUTHEN_TYPE");
      if (auType.equals("SERVICE")) {
         url = "jdbc:oracle:thin:@//localhost:port/dbName";
      }

      url = url.replace("localhost", hostName).replace("port", port).replace("dbName", dbName);
      url = url + (dbServer.equals("MYSQL") ? "?useUnicode=true&characterEncoding=UTF-8" : "");
      return url + (dbServer.equals("MSSQL") && "WIN".equals(auType) && domain != null ? ";Domain=" + domain + ";integratedSecurity=true" : "");
   }

   public static String getDSProp(String val, String key, String retCN) {
      String ret = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("DataSource", key), val, 0);
         DataObject obj = CommonUtil.getPersistence().get("DataSource", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("DataSource");
            ret = r.get(retCN).toString();
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return ret;
   }

   public static Hashtable getCurrentDBProviderValues(DataObject dObj) {
      Hashtable hash = new Hashtable();

      try {
         Row dsRow = dObj.getRow("DataSource");
         Row adapRow = dObj.getRow("DBAdapter");
         Row conRow = dObj.getRow("DBConnector");
         hash.put("DSNAME", dsRow.get("DSNAME"));
         hash.put("DSID", Long.toString((Long)dsRow.get("DSID")));
         hash.put("USERNAME", adapRow.get("USERNAME"));
         hash.put("PASSWORD", adapRow.get("PASSWORD"));
         hash.put("HOSTNAME", conRow.get("HOSTNAME"));
         hash.put("DBSERVER", conRow.get("DBSERVER"));
         hash.put("PORT", conRow.get("PORT"));
         hash.put("DBNAME", conRow.get("DBNAME"));
         hash.put("DOMAINNAME", conRow.get("DOMAINNAME"));
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return hash;
   }

   public static boolean addDataSource(Properties props) throws Exception {
      DBAdapter dbAdapter = PersistenceInitializer.createDBAdapter(props);
      if (props.getProperty("exceptionsorterclassname") == null) {
         props.setProperty("exceptionsorterclassname", dbAdapter.getDBSpecificExceptionSorterName());
      }

      Map map = dbAdapter.splitConnectionURL(props.getProperty("url"));
      props.setProperty("host", (String)map.get("Server"));
      DataSourcePlugIn dsPlugin = PersistenceInitializer.createDataSourcePlugIn(props);
      DataSource dataSource = dsPlugin.getDataSource();
      String dsName = props.getProperty("DSName");
      boolean isActive = Boolean.getBoolean(props.getProperty("isactive"));

      try {
         Connection c = null;

         try {
            c = dataSource.getConnection();
            dbAdapter.initialize(props);
            dbAdapter.validateVersion(c);
            if (props.getProperty("DBAdapter") != null && !props.getProperty("DBAdapter").contains("MssqlDBAdapter")) {
               dbAdapter.prepareDatabase(c);
            }
         } finally {
            if (c != null) {
               c.close();
            }
         }

         if (!isActive) {
            isActive = true;
         }

         dsVsDataSource.put(dsName, dataSource);
         dsVsHandler.put(dsName, dbAdapter);
      } catch (Exception var12) {
         var12.printStackTrace();
         if (isActive) {
            isActive = false;
         }
      }

      return isActive;
   }

   public static boolean isDataSourceNameExists(String dSName, Long dSId) {
      String oldDSId = getDSProp(dSName, "DSNAME", "DSID");
      return oldDSId != null && (dSId == null || !Long.valueOf(oldDSId).equals(dSId));
   }
}
