package com.zoho.waf.core.attack;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;

public abstract class Attack implements DataFormattable {
   private static final String TYPE = "TYPE";
   private static final String PAYLOAD = "PAYLOAD";
   private final AttackMeta meta;
   private final String payload;

   protected Attack(AttackMeta meta, String payload) {
      this.meta = meta;
      this.payload = payload;
   }

   protected Attack(DataFormat data) {
      this.meta = AttackMeta.valueOf(data.getString("TYPE"));
      this.payload = data.getString("PAYLOAD");
   }

   public AttackMeta getAttackMeta() {
      return this.meta;
   }

   public String getPayload() {
      return this.payload;
   }

   public abstract String getPayloadCarrier();

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("TYPE", this.getAttackMeta().name());
      data.put("PAYLOAD", this.getPayload());
      return data;
   }
}
