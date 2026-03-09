package com.manageengine.ads.fw.common.adsync.handler;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.persistence.DataAccessException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;
import org.json.JSONObject;

public interface ADSyncDBDumpInterface {
   String getUniqueId(JSONObject var1, Properties var2) throws Exception;

   Connection getBaseConnection(Connection var1) throws Exception;

   void createTableIfPossible(String var1, TableDefinition var2, String var3) throws SQLException, DataAccessException;

   void dropTableIfPossible(String var1) throws SQLException, DataAccessException;
}
