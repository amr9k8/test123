package com.zoho.waf.core.parser;

public interface IterativeParser extends Parser {
   boolean hasNext() throws Exception;

   Object next() throws Exception;
}
