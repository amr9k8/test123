package com.manageengine.idmf.fw.conditionalaccess.policies.assignments;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.util.Hashtable;
import org.json.JSONObject;

public interface CAPAssignmentInterface {
   void storeAssignmentDetails(Object var1, DataObject var2, JSONObject var3) throws DataAccessException;

   boolean isAssigned(int var1, int var2, Hashtable var3);

   JSONObject getAssignmentDetails(int var1);
}
