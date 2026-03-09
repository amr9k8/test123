package com.zoho.mickey.exception;

import com.adventnet.db.persistence.metadata.MetaDataException;

public class UncheckedMetaDataException extends RuntimeException {
   public UncheckedMetaDataException(MetaDataException e) {
      super(e);
   }
}
