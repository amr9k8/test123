package com.manageengine.ads.fw.common.table.transformer;

import com.adventnet.ds.query.Column;
import java.util.Map;
import org.json.JSONException;

public interface ComplianceUtilAdapter {
   Object getCompliancePolicyAction(Object var1, Map<Column, Object> var2, Map<Object, Object> var3) throws JSONException;
}
