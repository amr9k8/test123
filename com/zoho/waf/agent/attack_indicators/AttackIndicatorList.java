package com.zoho.waf.agent.attack_indicators;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;

public class AttackIndicatorList {
   private long attackIndicatorListAutoId;
   private String type;
   private List<String> attackIndicators;
   private static final String NAME = "NAME";
   private static final String ATTACK_INDICATOR_LIST_AUTO_ID = "ATTACK_INDICATOR_LIST_AUTO_ID";
   private static final String TYPE = "TYPE";
   public static final String RESOURCE_NAME = "AttackIndicatorList";
   public static final String ATTACK_INDICATOR = "AttackIndicator";

   public AttackIndicatorList(DataFormat ro) {
      this.attackIndicatorListAutoId = WAFCommonUtil.toLong(ro.get("ATTACK_INDICATOR_LIST_AUTO_ID"));
      this.type = ro.getString("TYPE");
      this.initAttackIndicators((JSONArray)ro.get("AttackIndicator".toLowerCase()));
   }

   private void initAttackIndicators(JSONArray attackIndicatorDatas) {
      if (this.attackIndicators == null) {
         this.attackIndicators = new ArrayList<>();
      }

      for (int i = 0; i < attackIndicatorDatas.length(); i++) {
         this.attackIndicators.add(attackIndicatorDatas.getJSONObject(i).getString("NAME"));
      }
   }

   public long getAttackIndicatorListAutoId() {
      return this.attackIndicatorListAutoId;
   }

   public List<String> getAttackIndicators() {
      return this.attackIndicators;
   }

   public String getType() {
      return this.type;
   }
}
