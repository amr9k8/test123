package com.adventnet.audit;

import com.adventnet.persistence.DataObject;
import java.util.Hashtable;

public interface CustomAuditProvider {
   DataObject getCustomRecords(DataObject var1, Hashtable var2);
}
