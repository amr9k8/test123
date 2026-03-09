package com.adventnet.db.migration.handler;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.zoho.net.handshake.HandShakeClient;
import com.zoho.net.handshake.HandShakePacket;
import com.zoho.net.handshake.HandShakeUtil;
import java.io.IOException;
import java.net.InetAddress;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Properties;
import java.util.logging.Logger;

public class DBMServerCheckPreHandler implements DBMigrationPrePostHandler {
   private static final Logger LOGGER = Logger.getLogger(DBMServerCheckPreHandler.class.getName());

   @Override
   public void preHandle() throws Exception {
      TableDefinition statusTableDef = this.getStatusTableDef();

      try (
         Connection srcConnection = DBMigrationUtil.getSrcConnection();
         Connection destConnection = DBMigrationUtil.getDestConnection();
      ) {
         if (DBMigrationUtil.getSrcDBAdapter().isTablePresentInDB(srcConnection, null, statusTableDef.getTableName())) {
            LOGGER.info(statusTableDef.getTableName() + " exists in source database. Trying to PING HandShakeServer.");
            this.addStatusTableDefToMetaData(statusTableDef);
            SelectQuery selectQuery = QueryConstructor.get(statusTableDef.getTableName(), (Criteria)null);
            DataSet statusTable = RelationalAPI.getInstance()
               .executeQuery(DBMigrationUtil.getSrcDBAdapter().getSQLGenerator().getSQLForSelect(selectQuery), srcConnection);
            boolean isHandShakeServerFound = Boolean.FALSE;

            try {
               while (statusTable.next()) {
                  HandShakeClient handShakeClient = HandShakeUtil.getHandShakeClient(statusTable.getString("HOST_NAME"), statusTable.getInt("LISTEN_PORT"));
                  if (handShakeClient != null) {
                     isHandShakeServerFound = Boolean.TRUE;
                     HandShakePacket pingMessagePacket = handShakeClient.getPingMessageAndExit("PING");
                     if (!pingMessagePacket.getMessage().equals("ALIVE") || HandShakeUtil.getHandShakeServerID() == pingMessagePacket.getHandShakeServerID()) {
                        LOGGER.warning("HandShakeServer started by current JVM, hence ignoring error.");
                        return;
                     }

                     this.throwException(pingMessagePacket);
                  } else {
                     LOGGER.info("HandShakePacket is null, hence starting HandShakeServer");
                  }
               }
            } catch (IOException var84) {
               LOGGER.warning("Unknown HandShakeServer. Starting new instance" + var84.getCause().getMessage());
               isHandShakeServerFound = Boolean.FALSE;
            } finally {
               statusTable.close();
            }

            if (!isHandShakeServerFound) {
               DataAccess.dropTable(statusTableDef.getTableName());
               this.updateSourceStatusTable(statusTableDef);
            }
         } else {
            HandShakeClient handShakeClient = HandShakeUtil.getHandShakeClient();
            if (handShakeClient == null && DBMigrationUtil.isDBMigrationRunning()) {
               this.updateSourceStatusTable(statusTableDef);
            } else {
               HandShakePacket pingPacket = handShakeClient.getPingMessageAndExit("PING");
               if (HandShakeUtil.getHandShakeServerID() == pingPacket.getHandShakeServerID()) {
                  LOGGER.warning("HandShakeServer started by current JVM, hence ignoring error.");
                  return;
               }

               this.throwException(pingPacket);
            }
         }

         if (!DBMigrationUtil.getDestDBAdapter().isTablePresentInDB(destConnection, null, statusTableDef.getTableName())) {
            try (Statement statement = destConnection.createStatement()) {
               DBMigrationUtil.getDestDBAdapter().createTable(statement, this.getStatusTableDef(), null);
               this.addDBMStatusInDestination("started");
            }
         }
      } catch (Throwable var90) {
         var90.printStackTrace();
         throw new Exception(var90);
      }
   }

   private void addDBMStatusInDestination(String status) throws Exception {
      String sql = "insert into DBMStatus(HOST_NAME,STATUS,START_TIME) values(?,?,?)";

      try (
         Connection dstConnection = DBMigrationUtil.getDestConnection();
         PreparedStatement statement = dstConnection.prepareStatement(sql);
      ) {
         Properties destProps = DBMigrationUtil.getDestDBAdapter().getDBProps();
         statement.setString(1, destProps.getProperty("Server"));
         statement.setString(2, status);
         statement.setTimestamp(3, new Timestamp(System.currentTimeMillis()));
         statement.execute();
      }
   }

   private void addStatusTableDefToMetaData(TableDefinition tableDef) throws MetaDataException {
      if (MetaDataUtil.getTableDefinitionByName(tableDef.getTableName()) == null) {
         MetaDataUtil.addTableDefinition("Persistence", tableDef);
      } else {
         LOGGER.warning(tableDef.getTableName() + " already loaded. Hence skipping");
      }
   }

   private void throwException(HandShakePacket pingMessagePacket) throws Exception {
      DBMigrationUtil.getHandlerFactory().getProgressNotifier().printMessage("\nAlready Server seems to be running.\n");
      DBMigrationUtil.getHandlerFactory().getProgressNotifier().printMessage(pingMessagePacket.toString());
      DBMigrationUtil.getHandlerFactory().getProgressNotifier().printMessage("\nPlease shutdown/stop the server and try DB migration once again.");
      throw new Exception("Already Server seems to be running");
   }

   protected void updateSourceStatusTable(TableDefinition td) throws IOException, DataAccessException {
      HandShakeUtil.startHandShakeServer();

      try (
         Connection connection = DBMigrationUtil.getSrcConnection();
         Statement statement = connection.createStatement();
      ) {
         DBMigrationUtil.getSrcDBAdapter().createTable(statement, td, null);
         this.addStatusTableDefToMetaData(td);
         DataObject statusData = DataAccess.constructDataObject();
         Row statusRow = new Row(td.getTableName());
         statusRow.set(
            "HOST_NAME", System.getProperty("bindaddress") != null ? System.getProperty("bindaddress") : InetAddress.getLoopbackAddress().getHostName()
         );
         statusRow.set("LISTEN_PORT", HandShakeUtil.getServerListeningPort());
         statusRow.set("START_TIME", new Timestamp(System.currentTimeMillis()));
         statusData.addRow(statusRow);
         LOGGER.info("Adding server status row in DBMStatus table.");
         DataAccess.add(statusData);
      } catch (MetaDataException | SQLException var35) {
         throw new DataAccessException(var35 + " Exception occurred while adding status in source DB.");
      }
   }

   @Override
   public void postHandle() throws Exception {
      String sqlQuery = "update DBMStatus set STATUS = ?, END_TIME = ?";

      try (
         Connection destConnection = DBMigrationUtil.getDestConnection();
         PreparedStatement statement = destConnection.prepareStatement(sqlQuery);
      ) {
         TableDefinition statusTableDef = this.getStatusTableDef();
         String tableName = statusTableDef.getTableName();
         if (DBMigrationUtil.getDestDBAdapter().isTablePresentInDB(destConnection, null, tableName)) {
            statement.setString(1, "completed");
            statement.setTimestamp(2, new Timestamp(System.currentTimeMillis()));
            statement.executeUpdate();
         }
      }
   }

   private TableDefinition getStatusTableDef() {
      TableDefinition td = new TableDefinition();
      PrimaryKeyDefinition pk = new PrimaryKeyDefinition();
      td.setTableName("DBMStatus");
      ColumnDefinition colDef = new ColumnDefinition();
      colDef.setColumnName("HOST_NAME");
      colDef.setDataType("CHAR");
      colDef.setMaxLength(255);
      td.addColumnDefinition(colDef);
      pk.setTableName(td.getTableName());
      pk.setName(td.getTableName() + "_PK");
      pk.addColumnName(colDef.getColumnName());
      td.setPrimaryKey(pk);
      ColumnDefinition c1 = new ColumnDefinition();
      c1.setColumnName("LISTEN_PORT");
      c1.setDataType("INTEGER");
      td.addColumnDefinition(c1);
      ColumnDefinition c2 = new ColumnDefinition();
      c2.setColumnName("STATUS");
      c2.setDataType("CHAR");
      td.addColumnDefinition(c2);
      ColumnDefinition c3 = new ColumnDefinition();
      c3.setColumnName("START_TIME");
      c3.setDataType("TIMESTAMP");
      td.addColumnDefinition(c3);
      ColumnDefinition c4 = new ColumnDefinition();
      c4.setColumnName("END_TIME");
      c4.setDataType("TIMESTAMP");
      td.addColumnDefinition(c4);
      td.setModuleName("Persitence");
      return td;
   }
}
