package com.zoho.toolkit.commons.internal.process;

@FunctionalInterface
public interface ProcessExecutor<R> {
   ProcessResult<R> execute(Exec<R> var1) throws Exception;
}
