package com.adventnet.persistence.migration;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;

public interface DDChangeListener {
   boolean preInvokeForAlterTable(AlterTableQuery var1) throws Exception;

   void postInvokeForAlterTable(AlterTableQuery var1) throws Exception;

   boolean preInvokeForCreateTable(TableDefinition var1) throws Exception;

   void postInvokeForCreateTable(TableDefinition var1) throws Exception;

   boolean preInvokeForDropTable(TableDefinition var1) throws Exception;

   void postInvokeForDropTable(TableDefinition var1) throws Exception;

   DDChangeListener.MigrationType getMigrationType();

   void setMigrationType(DDChangeListener.MigrationType var1);

   void handleExceptionForAlterTable(AlterTableQuery var1, Exception var2) throws Exception;

   void handleExceptionForCreateTable(TableDefinition var1, Exception var2) throws Exception;

   void handleExceptionForDropTable(TableDefinition var1, Exception var2) throws Exception;

   public static enum MigrationType {
      INSTALL,
      INSTALL_FAILURE,
      UNINSTALL,
      UNINSTALL_FAILURE;
   }
}
