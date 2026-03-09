package com.zoho.waf.util;

public interface CheckedIterator<I, E extends Exception> {
   boolean hasNext();

   I next() throws E;
}
