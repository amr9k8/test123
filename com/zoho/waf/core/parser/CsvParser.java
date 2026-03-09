package com.zoho.waf.core.parser;

import java.util.List;

public abstract class CsvParser implements Parser {
   protected String input;

   public CsvParser(String input) {
      this.input = input;
   }

   public abstract List<String[]> getRecords();
}
