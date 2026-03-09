package com.adventnet.db.adapter.mssql;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.DTSQLGenerator;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.QueryConstructionException;
import java.sql.Connection;
import java.util.logging.Logger;

public class MssqlCharDTSQLGenerator implements DTSQLGenerator {
   private static final Logger OUT = Logger.getLogger(MssqlCharDTSQLGenerator.class.getName());

   @Override
   public String getDefaultValue(Object defVal) {
      return defVal == null ? null : "'" + String.valueOf(defVal) + "'";
   }

   @Override
   public String getDBDataType(ColumnDefinition colDef) throws QueryConstructionException {
      int maxLength = colDef.getMaxLength();
      boolean keyOrUnique = colDef.isKey() || colDef.isUnique();
      String dataTypeStr = null;
      if (keyOrUnique && colDef.getMaxLength() > 4000) {
         throw new QueryConstructionException("Key or Unique Column size can not be more than 4000 characters");
      } else if (maxLength <= 4000 && maxLength != -1) {
         return maxLength == 0 ? "NVARCHAR(50)" : "NVARCHAR(" + maxLength + ")";
      } else {
         return "NVARCHAR(MAX)";
      }
   }

   @Override
   public String getDTSpecificEncryptionString(Column column, String value) {
      return value;
   }

   @Override
   public String getDTSpecificDecryptionString(Column column, String value) {
      return value;
   }

   @Override
   public String getValue(Object value, int comparator, boolean isCaseSensitive) {
      return value.toString();
   }

   @Override
   public String handleCaseSensitive(String value, boolean isCaseSensitive, boolean isEncrypted, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      Connection c = null;
      boolean isCaseInSensitiveCollation = true;
      String toggle_collation_string = RelationalAPI.getInstance().getDBAdapter().getSQLGenerator().getToggleCollation();
      if (value != null) {
         String append_Collation = RelationalAPI.getInstance().getDBAdapter().getSQLGenerator().isDBCS() == isCaseInSensitiveCollation
            ? ""
            : toggle_collation_string;
         value = value + append_Collation;
      }

      return value;
   }

   @Override
   public String getSQLForIndexColumn(IndexColumnDefinition icd) {
      return null;
   }
}
