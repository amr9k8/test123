package com.adventnet.db.persistence.metadata;

public interface MetaDataChangeListener {
   void metaDataChanged(MetaDataChangeEvent var1);

   void preMetaDataChange(MetaDataPreChangeEvent var1);
}
