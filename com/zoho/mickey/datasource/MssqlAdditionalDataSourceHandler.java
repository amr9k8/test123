package com.zoho.mickey.datasource;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.NamedDataSource;
import com.adventnet.persistence.PersistenceInitializer;
import java.sql.Connection;

public class MssqlAdditionalDataSourceHandler implements AdditionalDataSourceHandler {
   @Override
   public void addAdditionalDataSource(String dsType, NamedDataSource namedDS) throws Exception {
      if (PersistenceInitializer.getConfigurationValue("DBName").equals("mssql")) {
         try (Connection conn = namedDS.getConnection()) {
            RelationalAPI.getInstance().getDBAdapter().prepareDatabase(conn);
         }
      }
   }
}
