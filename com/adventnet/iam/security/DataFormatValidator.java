package com.adventnet.iam.security;

import java.util.List;

public abstract class DataFormatValidator {
   private static final String OPERATION_NOT_ALLOWED = "Operation Not Allowed";

   List<String> getKeySet() {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   String get(String key) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   List<String> getList(String key) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   void set(String key, String value) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   void setList(String key, List<String> value) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   boolean hasValidated(String key) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   ZSecConstants.DataType getDataFormatType() {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }
}
