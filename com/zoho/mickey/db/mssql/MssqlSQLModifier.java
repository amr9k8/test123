package com.zoho.mickey.db.mssql;

import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.mickey.db.AbstractSQLModifier;
import com.zoho.mickey.db.SQLModifier;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MssqlSQLModifier extends AbstractSQLModifier {
   private SQLModifier mssqlSQLModifier = new Mssql2008SQLModifier();
   private static final Logger LOGGER = Logger.getLogger(MssqlSQLModifier.class.getName());

   @Override
   public String getSQLForSelectWithRange(String sql, Range range) throws QueryConstructionException {
      return this.mssqlSQLModifier.getSQLForSelectWithRange(sql, range);
   }

   @Override
   public String getSQLForUnionWithRange(String unionSQL, Range range) throws QueryConstructionException {
      return this.mssqlSQLModifier.getSQLForUnionWithRange(unionSQL, range);
   }

   @Override
   public void initialize(Properties sqlModifierProperties) throws Exception {
      if (sqlModifierProperties == null) {
         LOGGER.log(Level.SEVERE, "SQLMOdifier Properties provided for initializing MssqlSQLModifier is null.So skipping initialization.");
      } else {
         if (AppResources.USE_OFFSETANDFETCH_FOR_RANGE && (Integer)sqlModifierProperties.get("dbVersion") >= 11) {
            if (Boolean.valueOf(PersistenceInitializer.getConfigurationValue("use_top_for_range"))) {
               throw new UnsupportedOperationException(
                  "Misconfiguration is present.Offset and Fetch for range queries cannot be supported if 'use_top_for_range' configuration is present ."
               );
            }

            LOGGER.info("Switching to Mssql 2012 SQLModifier as the sql server version is above 2008.");
            this.mssqlSQLModifier = new Mssql2012SQLModifier();
         }
      }
   }
}
