package com.adventnet.persistence.xml;

public class ConfigurationPopulationException extends Exception {
   public ConfigurationPopulationException(Throwable exc) {
      super(exc);
   }

   public ConfigurationPopulationException(String message) {
      super(message);
   }

   public ConfigurationPopulationException(String message, Throwable exc) {
      super(message, exc);
   }
}
