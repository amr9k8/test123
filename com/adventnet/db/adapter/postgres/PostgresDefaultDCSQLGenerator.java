package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.DefaultDCSQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import java.util.List;

public class PostgresDefaultDCSQLGenerator extends DefaultDCSQLGenerator {
   @Override
   public String getSQLForArchiveTableCheckConstraint(String invisibleTable, List<ColumnDefinition> colDefs) {
      StringBuilder buff = new StringBuilder();

      for (ColumnDefinition cd : colDefs) {
         buff.append("; ALTER TABLE ");
         buff.append(this.sqlGenerator.getDBSpecificTableName(invisibleTable));
         buff.append(" ADD ");
         buff.append(((PostgresSQLGenerator)this.sqlGenerator).getSQLForMaxSizeCheckConstraint(cd.getTableName(), cd.getColumnName(), cd.getMaxLength()));
      }

      return buff.toString();
   }
}
