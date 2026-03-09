package com.adventnet.persistence.fos.filereplication;

import com.adventnet.persistence.fos.FOSConfig;
import com.adventnet.persistence.fos.FOSException;
import java.util.List;

/** @deprecated */
public interface FileReplicationHandler {
   void initialize(FOSConfig var1, String var2) throws FOSException;

   void startReplication() throws FOSException;

   void stopReplication() throws FOSException;

   boolean completePendingReplication() throws FOSException;

   boolean replicateOnce(FOSConfig var1, List<String> var2) throws FOSException;
}
