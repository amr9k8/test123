package com.adventnet.persistence.fos.slave;

import com.adventnet.persistence.fos.FOSConfig;
import com.adventnet.persistence.fos.FOSException;

/** @deprecated */
public interface MasterHealthDetector {
   void initialize(FOSConfig var1) throws FOSException;

   boolean isMasterDown(String var1) throws FOSException;

   String getName();
}
