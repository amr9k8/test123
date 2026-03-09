package com.adventnet.authentication.listener;

import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSessionAttributeListener;
import javax.servlet.http.HttpSessionBindingEvent;

public class AttributeListener implements HttpSessionAttributeListener {
   private static Logger logger = Logger.getLogger(AttributeListener.class.getName());

   public AttributeListener() {
      logger.log(Level.FINER, "initialized....");
   }

   public void attributeAdded(HttpSessionBindingEvent event) {
      String name = event.getName();
      Object value = event.getValue();
      logger.log(Level.FINER, "attribute by name : {0} added with value : {1}", new Object[]{name, value});
   }

   public void attributeRemoved(HttpSessionBindingEvent event) {
      String name = event.getName();
      Object value = event.getValue();
      logger.log(Level.FINER, "attribute by name : {0} removed with value : {1}", new Object[]{name, value});
   }

   public void attributeReplaced(HttpSessionBindingEvent event) {
      String name = event.getName();
      Object value = event.getValue();
      logger.log(Level.FINER, "attribute by name : {0} replaced with value : {1}", new Object[]{name, value});
   }
}
