package com.adventnet.db.adapter;

import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.mickey.api.DataTypeUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DTTransformationUtil {
   private static final Logger OUT = Logger.getLogger(DTTransformationUtil.class.getName());

   public static Object transform(String tableName, String columnName, Object value, String dataType) throws DataAccessException {
      String database = PersistenceInitializer.getConfigurationValue("DBName");
      return transform(tableName, columnName, value, dataType, database);
   }

   public static Object transform(String tableName, String columnName, Object value, String dataType, String dbType) throws DataAccessException {
      if (DataTypeUtil.isUDT(dataType)) {
         DTTransformer dtTransformer = DataTypeManager.getDataTypeDefinition(dataType).getDTTransformer(dbType);
         if (dtTransformer != null) {
            try {
               return dtTransformer.transform(tableName, columnName, value, dataType);
            } catch (Exception var7) {
               OUT.log(Level.SEVERE, "Exception during transforming data.", (Throwable)var7);
               throw new DataAccessException("Exception during transforming data." + var7);
            }
         } else {
            throw new IllegalArgumentException(
               "Transformer is not defined for the type :: " + DataTypeManager.getDataTypeDefinition(dataType).getDataType() + ", for the DB : " + dbType
            );
         }
      } else {
         throw new IllegalArgumentException("Unknown UDT DataType: " + dataType);
      }
   }

   public static Object unTransform(String tableName, String columnName, Object value, String dataType) throws DataAccessException {
      String database = PersistenceInitializer.getConfigurationValue("DBName");
      return unTransform(tableName, columnName, value, dataType, database);
   }

   public static Object unTransform(String tableName, String columnName, Object value, String dataType, String dbType) throws DataAccessException {
      if (DataTypeUtil.isUDT(dataType)) {
         DTTransformer dtTransformer = DataTypeManager.getDataTypeDefinition(dataType).getDTTransformer(dbType);
         if (dtTransformer != null) {
            try {
               return dtTransformer.unTransform(tableName, columnName, value, dataType);
            } catch (Exception var7) {
               OUT.log(Level.SEVERE, "Exception during transforming data.", (Throwable)var7);
               throw new DataAccessException("Exception during transforming data." + var7);
            }
         } else {
            throw new IllegalArgumentException("Transformer is not defined for the type :: " + DataTypeManager.getDataTypeDefinition(dataType).getDataType());
         }
      } else {
         throw new IllegalArgumentException("Unknown UDT DataType: " + dataType);
      }
   }
}
