package com.adventnet.db.persistence.internal;

import com.adventnet.db.persistence.SequenceGeneratorBean;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SequenceGeneratorEJB extends SequenceGeneratorBean {
   private static final Logger LOGGER = Logger.getLogger(SequenceGeneratorEJB.class.getName());

   public void initialize(DataObject dataObject, HashMap beanProps) {
      String propName = "BATCH-SIZE";
      Object propValue = beanProps.get(propName);
      if (propValue == null) {
         try {
            Iterator propIterator = dataObject.getRows("BeanProperties");

            while (propIterator.hasNext()) {
               Row propRow = (Row)propIterator.next();
               if (((String)propRow.get("PROPERTYNAME")).equals(propName)) {
                  propValue = propRow.get("PROPERTYVALUE");
               }
            }
         } catch (DataAccessException var8) {
            throw new IllegalStateException("Exception occured while fetching the BeanProperties");
         }
      }

      try {
         this.batchSize = new Long((String)propValue);
         if (this.batchSize < 1L) {
            this.batchSize = 300L;
            LOGGER.log(
               Level.WARNING,
               "Invalid value :: {0} specified for the BATCH-SIZE property of SequenceGeneratorBean. Hence an default value 300 is set as the BATCH-SIZE",
               propValue
            );
         }
      } catch (NumberFormatException var7) {
         LOGGER.log(Level.SEVERE, "Exception while initialize", (Throwable)var7);
         LOGGER.log(
            Level.WARNING,
            "Illegal value :: {0} specified for the BATCH-SIZE property of SequenceGeneratorBean. Hence an default value 300 is set as the BATCH-SIZE",
            propValue
         );
         this.batchSize = 300L;
      }
   }
}
