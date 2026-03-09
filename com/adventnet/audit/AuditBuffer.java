package com.adventnet.audit;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuditBuffer {
   private static String className = AuditBuffer.class.getName();
   private static Logger logger = Logger.getLogger(className);
   private int bufferSize = 10;
   private int batchSize = 5;
   private String bufferedTableName = null;
   private int currentSize = 0;
   private Vector bufferedRecords = new Vector(this.bufferSize);

   public AuditBuffer(String tableName, int buffersize, int batchsize) {
      this.bufferedTableName = tableName;
      this.bufferSize = buffersize;
      this.batchSize = batchsize;
      this.bufferedRecords.setSize(this.bufferSize);
   }

   public synchronized void addRecord(DataObject dobj) {
      if (dobj == null) {
         logger.log(Level.INFO, "DataObject passed as arg to addRecord is null. Hence ignored");
      } else {
         if (this.bufferedRecords == null) {
            this.bufferedRecords = new Vector(this.bufferSize);
         }

         this.bufferedRecords.add(this.currentSize, dobj);
         this.currentSize++;
         logger.log(Level.INFO, "Buffer size = {0}, Current size of buffer = {1}", new Object[]{new Integer(this.bufferSize), new Integer(this.currentSize)});
         if (this.currentSize >= this.bufferSize) {
            this.saveRecords();
            this.currentSize = 0;
         }

         logger.exiting(className, "addRecord");
      }
   }

   public synchronized void saveRecords() {
      logger.entering(className, "saveRecords");
      if (this.bufferedRecords == null) {
         logger.log(Level.INFO, "BufferedRecords vector to save is NULL. Hence ignored");
      } else {
         try {
            if (this.batchSize > 0) {
               int lastIndex = 0;

               for (int recsSize = 0; lastIndex < this.currentSize; lastIndex += this.batchSize) {
                  if (lastIndex + this.batchSize < this.currentSize) {
                     recsSize = this.batchSize;
                  } else {
                     recsSize = this.currentSize - lastIndex;
                  }

                  DataObject addBatchRec = DataAccess.constructDataObject();
                  DataObject temp = null;

                  for (int i = lastIndex; i < recsSize + lastIndex; i++) {
                     temp = (DataObject)this.bufferedRecords.elementAt(i);
                     addBatchRec.merge(temp);
                  }

                  try {
                     DataAccess.add(addBatchRec);
                  } catch (DataAccessException var7) {
                     logger.log(Level.SEVERE, "Exception while saving buffered records in batch", (Throwable)var7);
                  }
               }
            } else {
               for (int m = 0; m < this.currentSize; m++) {
                  try {
                     if (this.bufferedRecords != null) {
                        DataObject temp = (DataObject)this.bufferedRecords.elementAt(m);
                        if (temp != null) {
                           DataAccess.add(temp);
                        }
                     } else {
                        logger.log(Level.WARNING, "bufferedRecords is null when trying to save buffered records");
                     }
                  } catch (DataAccessException var6) {
                     logger.log(Level.SEVERE, "Exception while saving buffered records ", (Throwable)var6);
                  }
               }
            }
         } catch (Exception var8) {
            logger.log(Level.SEVERE, "Exception when saving buffered audit records ", (Throwable)var8);
         }

         this.bufferedRecords.removeAllElements();
         this.currentSize = 0;
         this.bufferedRecords.setSize(this.bufferSize);
         logger.exiting(className, "saveBuffer");
      }
   }

   public void setBufferSize(int size) {
      if (this.currentSize >= size) {
         this.saveRecords();
         this.currentSize = 0;
      }

      this.bufferSize = size;
      this.bufferedRecords.setSize(this.bufferSize);
      logger.log(Level.FINEST, "Buffer size set to : {0}", new Integer(this.bufferSize));
   }
}
