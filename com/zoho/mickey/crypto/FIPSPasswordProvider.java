package com.zoho.mickey.crypto;

import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.zoho.mickey.exception.PasswordException;
import java.util.Properties;

public class FIPSPasswordProvider extends DefaultDBPasswordProvider {
   @Override
   public String getPassword(Object context) throws PasswordException {
      if (context instanceof Properties) {
         Properties pwProps = (Properties)context;
         return !Boolean.valueOf(PersistenceInitializer.getConfigurationValue("fips.file.changes.configured"))
               && !Boolean.parseBoolean(pwProps.getProperty("fips", "true"))
            ? super.getPassword(context)
            : PersistenceUtil.generateRandomPassword();
      } else {
         throw new PasswordException("Unknown context for getPassword()!! Only Database Properties can be given. ");
      }
   }
}
