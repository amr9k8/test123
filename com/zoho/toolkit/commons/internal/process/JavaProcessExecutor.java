package com.zoho.toolkit.commons.internal.process;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public class JavaProcessExecutor<R> implements ProcessExecutor<R> {
   @Override
   public ProcessResult<R> execute(Exec<R> exec) throws Exception {
      exec.commandLogger().accept(exec.command());
      Process process = this.createProcess(exec);
      ProcessResult<R> result = this.execute(process, exec);
      exec.resultLogger().accept(result);
      return result;
   }

   protected Process createProcess(Exec<R> exec) throws Exception {
      return this.createProcessBuilder(exec).start();
   }

   protected ProcessBuilder createProcessBuilder(Exec<R> exec) {
      ProcessBuilder pb = new ProcessBuilder(exec.command());
      exec.directory().map(dir -> {
         return pb.directory(dir.getAbsoluteFile());
      });
      pb.environment().putAll(exec.environment());
      pb.redirectErrorStream(true);
      return pb;
   }

   protected ProcessResult<R> execute(Process process, Exec<R> exec) throws InterruptedException {
      return exec.streamHandler().isPresent() ? this.executeAndCheckContent(process, exec) : this.simpleExecute(process, exec);
   }

   private ProcessResult<R> simpleExecute(Process process, Exec<R> exec) throws InterruptedException {
      int exitValue = process.waitFor();
      process.destroy();
      boolean cleanup = exec.processCleaner().test(process);
      return new ProcessResult<>(exitValue, ErrorState.STATE.NO_ERROR, cleanup, null);
   }

   protected ProcessResult<R> executeAndCheckContent(Process process, Exec<R> exec) throws InterruptedException {
      boolean cleanup = true;
      boolean doneCleanup = false;
      Optional<Supplier<ExecutorService>> executorServiceSupplier = exec.executorService();
      StreamHandler<? extends R> streamHandler = exec.streamHandler().get().get();
      ErrorState errorState = streamHandler.errorState();

      int exitValue;
      try {
         if (executorServiceSupplier.isPresent()) {
            ExecutorService executorService = executorServiceSupplier.get().get();

            try {
               Future<?> outputFuture = executorService.submit(() -> {
                  streamHandler.onOutputStream(process::getOutputStream);
               });
               Future<?> errorFuture = executorService.submit(() -> {
                  streamHandler.onErrorStream(process::getErrorStream);
               });
               Future<?> inputFuture = executorService.submit(() -> {
                  streamHandler.onInputStream(process::getInputStream);
               });
               if (exec.timeout() > 0L) {
                  boolean waitFor = process.waitFor(exec.timeout(), exec.timeUnit());
                  cleanup = this.processCleanup(process, streamHandler, exec);
                  doneCleanup = true;
               } else {
                  long oneSecondInMillis = TimeUnit.SECONDS.toMillis(1L);

                  while (!outputFuture.isDone() || !errorFuture.isDone() || !inputFuture.isDone()) {
                     if (errorState.errorState() == ErrorState.STATE.ERROR_FATAL) {
                        cleanup = this.processCleanup(process, streamHandler, exec);
                        doneCleanup = true;
                        break;
                     }

                     this.sleep(oneSecondInMillis);
                  }
               }
            } finally {
               if (exec.destroyExecutor()) {
                  executorService.shutdown();
               }
            }
         } else {
            streamHandler.onOutputStream(process::getOutputStream);
            if (exec.timeout() <= 0L) {
               process.waitFor();
               streamHandler.onErrorStream(process::getErrorStream);
               if (errorState.errorState() == ErrorState.STATE.ERROR_FATAL) {
                  cleanup = this.processCleanup(process, streamHandler, exec);
                  doneCleanup = true;
               }

               streamHandler.onInputStream(process::getInputStream);
               if (errorState.errorState() == ErrorState.STATE.ERROR_FATAL) {
                  cleanup = this.processCleanup(process, streamHandler, exec);
                  doneCleanup = true;
               }
            } else {
               boolean waitFor = process.waitFor(exec.timeout(), exec.timeUnit());
               cleanup = this.processCleanup(process, streamHandler, exec);
               doneCleanup = true;
            }
         }

         if (!doneCleanup) {
            cleanup = this.processCleanup(process, streamHandler, exec);
         }

         exitValue = process.exitValue();
      } catch (Exception var21) {
         try {
            this.processCleanup(process, streamHandler, exec);
         } catch (Exception var19) {
            var21.addSuppressed(var19);
            throw var21;
         }

         throw var21;
      }

      return new ProcessResult<>(exitValue, errorState.errorState(), cleanup, (R)streamHandler.result());
   }

   private void sleep(long millis) {
      try {
         Thread.sleep(millis);
      } catch (InterruptedException var4) {
      }
   }

   protected boolean processCleanup(Process process, StreamHandler<? extends R> streamHandler, Exec<R> exec) {
      process.destroy();
      streamHandler.cleanup();
      return exec.processCleaner().test(process);
   }
}
