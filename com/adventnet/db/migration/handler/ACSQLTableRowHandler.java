package com.adventnet.db.migration.handler;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.DynamicValueHandlerRepositry;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.adventnet.persistence.xml.XmlRowTransformer;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public class ACSQLTableRowHandler extends AbstractDBMigrationHandler {
   private static final Logger LOGGER = Logger.getLogger(ACSQLTableRowHandler.class.getName());
   private static DataObject acSQLDo = null;

   @Override
   public Row preInvokeForInsert(Row row) throws Exception {
      try {
         Row found = getAcSQLDo().getRow("ACSQLString", row);
         if (found != null) {
            LOGGER.info("DB specific ACSQLString found " + found);
            row.set("SQL", found.get("SQL"));
            row.set("GROUPBYUSED", found.get("GROUPBYUSED"));
         } else {
            LOGGER.info("Unknown ACSQLString string row found. QUERYID :: " + row.get("QUERYID"));
            if (DBMigrationUtil.getSrcDBType() == DBMigrationUtil.getDestDBType()) {
               LOGGER.info("Source and destination db types are same. unknown row's SQL is fetched from DB,");
               row.set("SQL", this.getACSQLFromDB(row));
            } else if (this.ignoreUnknownACSQLStrings()) {
               return null;
            }
         }

         if (row.get("SQL") == null) {
            LOGGER.info("Unable to identify destination DB compatible ACSQLString query. QUERYID :: " + row.get("QUERYID"));
         }

         return row;
      } catch (Exception var3) {
         var3.printStackTrace();
         throw var3;
      }
   }

   @Override
   public List<String> getSelectColumns(SelectQuery sQuery) throws Exception {
      List<String> colNames = super.getSelectColumns(sQuery);
      colNames.add("SQL");
      colNames.add("GROUPBYUSED");
      return colNames;
   }

   protected boolean ignoreUnknownACSQLStrings() {
      return false;
   }

   protected String getACSQLFromDB(Row row) throws DataAccessException {
      SelectQuery selectQuery = QueryConstructor.get("ACSQLString", row);
      DataObject dataObject = DataAccess.get(selectQuery);
      return (String)dataObject.getFirstRow("ACSQLString").get("SQL");
   }

   public static DataObject getAcSQLDo() throws Exception {
      if (acSQLDo == null) {
         setAcSQLDo();
      }

      return acSQLDo;
   }

   public static void setAcSQLDo() throws Exception {
      try {
         loadAllDVH();
         SelectQuery sq = new SelectQueryImpl(Table.getTable("ConfFile"));
         sq.addSelectColumn(Column.getColumn("ConfFile", "FILEID"));
         sq.addSelectColumn(Column.getColumn("ConfFile", "URL"));
         List<Join> joins = QueryConstructor.getJoins(new ArrayList<String>() {
            {
               this.add("ConfFile");
               this.add("UVHValues");
            }
         });
         joins.add(
            new Join("UVHValues", "SelectQuery", new Criteria(Column.getColumn("UVHValues", "GENVALUES"), Column.getColumn("SelectQuery", "QUERYID"), 0), 2)
         );
         joins.addAll(QueryConstructor.getJoins(new ArrayList<String>() {
            {
               this.add("SelectQuery");
               this.add("ACSQLString");
            }
         }));

         for (Join join : joins) {
            sq.addJoin(join);
         }

         sq.setDistinct(true);
         sq.setCriteria(new Criteria(Column.getColumn("UVHValues", "TABLE_NAME"), "SelectQuery", 0));
         LOGGER.fine(RelationalAPI.getInstance().getSelectSQL(sq));
         DataObject dob = DataAccess.get(sq);
         Iterator rows = dob.getRows("ConfFile");
         LOGGER.info("ConfFiles :::: " + dob);
         XmlRowTransformer rowTransformer = DynamicValueHandlerRepositry.getRowTransformer("ACSQLString");
         acSQLDo = new WritableDataObject();
         String serverHome = AppResources.SERVER_HOME.replace("\\", "/");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            LOGGER.info("ConfFile row" + row);
            Map map = Xml2DoConverter.getPatternVsValue((Long)row.get("FILEID"));
            File confFile = new File(((String)row.get("URL")).replaceAll("^.*\\{server.home\\}", serverHome));
            LOGGER.info("Parsing ACSQLString DO-XML from :: " + confFile.getAbsolutePath());
            DataObject conf = Xml2DoConverter.transform(new URL(URLDecoder.decode(confFile.toURI().toURL().toExternalForm(), "UTF-8")), true, map);
            LOGGER.info("Forming ACSQLString do");
            Iterator acSQLRows = conf.getRows("ACSQLString");

            while (acSQLRows.hasNext()) {
               acSQLDo.addRow((Row)acSQLRows.next());
            }
         }

         LOGGER.fine("DB Specific ACSQLString do ::: " + acSQLDo);
      } catch (Throwable var11) {
         var11.printStackTrace();
         throw new Exception(var11);
      }
   }

   public static void loadAllDVH() throws Exception {
      DynamicValueHandlerRepositry dvhrep = new DynamicValueHandlerRepositry();
      dvhrep.parse(DataDictionary.class.getResource("conf/dynamic-value-handlers.xml"));
      Iterator moduleItr = DataAccess.get("Module", (Criteria)null).getRows("Module");

      while (moduleItr.hasNext()) {
         Row moduleRow = (Row)moduleItr.next();
         String moduleName = (String)moduleRow.get(3);
         String moduleDir = AppResources.SERVER_HOME + File.separator + "conf" + File.separator + moduleName + File.separator;
         File f = new File(moduleDir + "dynamic-value-handlers.xml");
         if (f.exists()) {
            URL dvhurl = new URL(URLDecoder.decode(f.toURI().toURL().toExternalForm(), "UTF-8"));
            dvhrep.parse(dvhurl);
         }
      }
   }

   @Override
   public void preInvokeForFetchdata(SelectQuery sQuery) throws Exception {
      LOGGER.warning("Removing ACSQLString.SQL, ACSQLString.GROUPBYUSED columns from the select column list.");
      sQuery.removeSelectColumn(Column.getColumn("ACSQLString", "SQL"));
      sQuery.removeSelectColumn(Column.getColumn("ACSQLString", "GROUPBYUSED"));
      setAcSQLDo();
      super.preInvokeForFetchdata(sQuery);
   }

   public void set(Object obj) {
   }

   public DataObject get() {
      return null;
   }
}
