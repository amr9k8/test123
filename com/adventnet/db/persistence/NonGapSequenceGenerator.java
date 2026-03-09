package com.adventnet.db.persistence;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.Counter;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.PersistenceInitializer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class NonGapSequenceGenerator implements SequenceGenerator {
   private static Logger out = Logger.getLogger(NonGapSequenceGenerator.class.getName());
   protected String name;
   protected long startValue = 0L;
   private static final boolean USE_NEW_TRANSATION = RelationalAPI.getInstance().getDBAdapter().getDBType().equals("mssql");

   @Override
   public void init(String name) throws PersistenceException {
      this.name = name;
      if (name != null && name.trim().length() != 0) {
         String seqGenStartValue = PersistenceInitializer.getConfigurationValue("SeqGenStartValue");
         if (seqGenStartValue != null) {
            this.startValue = Long.parseLong(seqGenStartValue);
         }

         long sv = (Long)this.getStartValue();
         long mv = (Long)this.getMaxValue();
         if (sv > mv) {
            throw new IllegalArgumentException(
               "startValue :: [" + sv + "] cannot be more than maxValue :: [" + mv + "] in the sequence generator :: [" + name + "]"
            );
         } else {
            out.log(Level.FINEST, "{0} : after init", this);
         }
      } else {
         throw new IllegalArgumentException("SeqName cannot be null or empty");
      }
   }

   @Override
   public Object setValue(Object val) throws DataAccessException {
      out.log(Level.WARNING, "Ignoring setValue for {0}", this.name);
      return val;
   }

   @Override
   public Object nextValue() throws RuntimeException {
      try {
         return USE_NEW_TRANSATION ? Counter.nextValueInNewTransaction(this.name, this.startValue) : Counter.nextValue(this.name, this.startValue);
      } catch (DataAccessException var2) {
         out.log(Level.SEVERE, "Exception in nextValue for context {0}", this.name);
         out.log(Level.SEVERE, "", (Throwable)var2);
         throw new RuntimeException(var2);
      }
   }

   @Override
   public void cleanup() throws PersistenceException {
      out.log(Level.FINEST, "{0} : cleanup called.", this);
   }

   @Override
   public void remove() throws PersistenceException {
      try {
         Counter.remove(this.name);
      } catch (DataAccessException var2) {
         out.log(Level.SEVERE, "Exception Occured while removing sequence generator \" " + this.name + " \" ", (Throwable)var2);
         throw new PersistenceException(var2.getMessage(), var2);
      }
   }

   @Override
   public String getName() {
      return this.name;
   }

   @Override
   public Object getMaxValue() {
      return Long.MAX_VALUE;
   }

   @Override
   public Object getCurrentValue() {
      try {
         return Counter.getCurrentValue(this.name, this.startValue);
      } catch (DataAccessException var2) {
         out.log(Level.SEVERE, "Exception Occured while fetching current value for the sequence generator \" " + this.name + " \" ", (Throwable)var2);
         return null;
      }
   }

   @Override
   public int getBatchSize() {
      out.log(Level.WARNING, "Ignoring getBatchSize for {0}", this.name);
      return 0;
   }

   @Override
   public Object getStartValue() {
      return this.startValue;
   }

   @Override
   public void renameTo(String newName) throws PersistenceException {
      try {
         Counter.renameSequenceName(this.name, newName);
      } catch (DataAccessException var3) {
         throw new PersistenceException(var3.getMessage(), var3);
      }

      this.name = newName;
   }
}
