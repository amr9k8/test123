package com.zoho.waf.agent;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.regex.Pattern;

public class WAFRegex implements DataFormattable {
   private static final String NAME = "NAME";
   private static final String VALUE = "VALUE";
   private static final String ID = "ID";
   private String name;
   private String value;
   private Pattern pattern;
   private long id;

   public WAFRegex(DataFormat dataFormat) {
      this.name = dataFormat.getString("NAME");
      this.value = dataFormat.getString("VALUE");
      this.id = WAFCommonUtil.toLong(dataFormat.get("ID"));
      this.pattern = Pattern.compile(this.value);
   }

   public String getName() {
      return this.name;
   }

   public String getValue() {
      return this.value;
   }

   public Pattern getCompiledPattern() {
      return this.pattern;
   }

   public long getId() {
      return this.id;
   }

   @Override
   public DataFormat getData(FormatFactory format) {
      DataFormat data = format.newInstance();
      data.put("NAME", this.getName());
      data.put("VALUE", this.getValue());
      data.put("ID", this.getId());
      return data;
   }
}
