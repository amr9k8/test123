package com.zoho.mickey.server.readonly;

public interface ContextHandler {
   default Object getContext(Object data) {
      return null;
   }

   default void setContext(Object data, Object context) {
   }
}
