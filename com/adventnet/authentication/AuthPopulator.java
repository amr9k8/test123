package com.adventnet.authentication;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.xml.ConfigurationPopulationException;
import com.adventnet.persistence.xml.ConfigurationPopulator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuthPopulator implements ConfigurationPopulator {
   private static String className = AuthPopulator.class.getName();
   private static Logger out = Logger.getLogger(className);

   public void populate(DataObject confData) throws ConfigurationPopulationException {
      out.entering(className, "AuthPopulatior");

      try {
         AuthDBUtil.populateAuthConf(confData);
      } catch (ConfigurationPopulationException var7) {
         out.log(Level.SEVERE, "Error occured during population of conf file " + confData, (Throwable)var7);
         throw var7;
      } catch (Exception var8) {
         throw new ConfigurationPopulationException(var8);
      } finally {
         out.exiting(className, "AuthPopulator");
      }
   }

   public void update(DataObject confData) throws ConfigurationPopulationException {
      out.entering(className, "AuthPopulatior");

      try {
         AuthDBUtil.updateAuthConf(confData);
      } catch (ConfigurationPopulationException var7) {
         out.log(Level.SEVERE, "Error occured during population of conf file " + confData, (Throwable)var7);
         throw var7;
      } catch (Exception var8) {
         throw new ConfigurationPopulationException(var8);
      } finally {
         out.exiting(className, "AuthPopulator");
      }
   }
}
