package com.manageengine.ads.fw.onpremise.adsync.handler;

import com.adventnet.cp.WrappedConnection;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.adsync.handler.ADSyncDBDumpInterface;
import com.zoho.cp.LogicalConnection;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class OnPremADSyncDBHandler implements ADSyncDBDumpInterface {
   private static final Logger LOGGER = Logger.getLogger(OnPremADSyncDBHandler.class.getName());

   @Override
   public String getUniqueId(JSONObject attrValuesInJson, Properties propertiesForUHVGeneration) throws Exception {
      if (propertiesForUHVGeneration != null && attrValuesInJson != null) {
         String guid = propertiesForUHVGeneration.get("objectGUID").toString();
         String objectID = propertiesForUHVGeneration.get("objectType").toString();
         String tableName = propertiesForUHVGeneration.get("tableName").toString();
         if (guid != null && objectID != null && tableName != null) {
            Long uvhId = ObjectUVHCache.getInstance().getUniqueId(guid, Integer.parseInt(objectID));
            String newUniqueId;
            if (uvhId == null) {
               newUniqueId = ObjectUVHCache.getInstance().getNewUniqueId(guid, Integer.parseInt(objectID), tableName);
               if (attrValuesInJson.has("distinguishedName")) {
                  String dn = ((JSONArray)attrValuesInJson.get("distinguishedName")).get(0).toString();
                  ObjectUVHCache.getInstance().addDnToHash(dn, Long.parseLong(newUniqueId), Integer.parseInt(objectID));
               }
            } else {
               newUniqueId = uvhId.toString();
               if (attrValuesInJson.has("distinguishedName")) {
                  String dn = ((JSONArray)attrValuesInJson.get("distinguishedName")).get(0).toString();
                  Long oldDNUvh = ObjectUVHCache.getInstance().getUniqueIdForDN(dn, Integer.parseInt(objectID));
                  if (oldDNUvh == null && ObjectUVHCache.getInstance().hasDN(Integer.parseInt(objectID), uvhId)) {
                     ObjectUVHCache.getInstance().removeDN(Integer.parseInt(objectID), uvhId);
                  }

                  ObjectUVHCache.getInstance().addDnToHash(dn, Long.parseLong(newUniqueId), Integer.parseInt(objectID));
               }
            }

            return newUniqueId;
         } else {
            LOGGER.log(Level.SEVERE, "not able to find the required prop for uvh generation : " + propertiesForUHVGeneration);
            throw new Exception("insufficient data for uvh generation");
         }
      } else {
         throw new Exception("something went wrong either property or json is null");
      }
   }

   @Override
   public Connection getBaseConnection(Connection connection) throws Exception {
      return connection instanceof WrappedConnection
         ? ((LogicalConnection)((WrappedConnection)connection).getConnection(0)).getPhysicalConnection()
         : ((LogicalConnection)connection).getPhysicalConnection();
   }

   @Override
   public void createTableIfPossible(String module, TableDefinition tableDefinition, String type) throws SQLException, DataAccessException {
      DataAccess.createTable(module, tableDefinition, type);
   }

   @Override
   public void dropTableIfPossible(String tableName) throws SQLException, DataAccessException {
      DataAccess.dropTable(tableName);
   }
}
