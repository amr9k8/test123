package com.adventnet.ds.query;

import com.adventnet.db.adapter.BulkInsertObject;
import com.adventnet.db.adapter.SQLGenerator;
import com.adventnet.db.migration.handler.NonMickeyTableHandlerUtil;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.tree.ConfTree;
import com.zoho.conf.tree.ConfTreeBuilder;
import java.io.File;
import java.sql.SQLException;
import java.util.logging.Logger;

public class BulkLoadStatementGenerator {
   private static ConfTree confTree = null;
   private static final Logger LOGGER = Logger.getLogger(BulkLoadStatementGenerator.class.getName());
   static String confFilePath = AppResources.SERVER_HOME + File.separator + "conf" + File.separator + "bulk_statement.conf";

   public static String getBulkSQL(BulkLoad bulk, BulkInsertObject bio, SQLGenerator sqlGen) throws QueryConstructionException, MetaDataException, SQLException {
      String bulkSQL = NonMickeyTableHandlerUtil.getSQLFor(confTree, "bulk.insert", bulk.getTableName(), bulk.geDBName());
      return bulkSQL != null ? bulkSQL : sqlGen.getBulkSql(bulk, bio);
   }

   public static String getBulkUpdateSQL(BulkLoad bulk, BulkInsertObject bio, SQLGenerator sqlGen) throws QueryConstructionException, MetaDataException, SQLException {
      String bulkUpdateSQL = NonMickeyTableHandlerUtil.getSQLFor(confTree, "bulk.update", bulk.getTableName(), bulk.geDBName());
      return bulkUpdateSQL != null ? bulkUpdateSQL : sqlGen.formBulkUpdateSql(bulk);
   }

   static {
      try {
         File nonMickeyConf = new File(confFilePath);
         if (!nonMickeyConf.exists()) {
            LOGGER.info("bulk_statement.conf file not found...");
         } else {
            confTree = ((ConfTreeBuilder)ConfTreeBuilder.confTree().fromConfFile(confFilePath)).build();
            LOGGER.info("bulk_statement.conf file is initialized");
         }
      } catch (Exception var1) {
         LOGGER.severe("Exception occurred while parsing bulk_statement.conf" + var1.getMessage());
         var1.printStackTrace();
      }
   }
}
