package com.v7878.vmtools;

import static com.v7878.unsafe.ArtMethodUtils.setExecutableEntryPoint;

import com.v7878.unsafe.invoke.EmulatedStackFrame;
import com.v7878.unsafe.invoke.Transformers.AbstractTransformer;

import java.lang.invoke.MethodHandle;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public interface HookTransformer {
    void transform(MethodHandle original, EmulatedStackFrame frame) throws Throwable;
}

final class HookTransformerImpl extends AbstractTransformer {
    private final MethodHandle original;
    private final HookTransformer transformer;

    HookTransformerImpl(MethodHandle original, HookTransformer transformer) {
        this.original = original;
        this.transformer = transformer;
    }

    @Override
    protected void transform(MethodHandle thiz, EmulatedStackFrame frame) throws Throwable {
        frame.type(original.type());
        transformer.transform(original, frame);
    }
}

final class ReflectiveOriginalImpl extends AbstractTransformer {
    private final Method backup;
    private final long trampolineEntry;

    ReflectiveOriginalImpl(Method backup, long trampolineEntry) {
        this.backup = backup;
        this.trampolineEntry = trampolineEntry;
    }

    @Override
    protected void transform(MethodHandle thiz, EmulatedStackFrame frame) throws Throwable {
        // restore the trampoline entry after original method call
        setExecutableEntryPoint(backup, trampolineEntry);

        var accessor = frame.accessor();
        int n = frame.type().parameterCount();
        Object[] args = new Object[n];
        for (int i = 0; i < n; i++) {
            args[i] = accessor.getValue(i);
        }

        Object result;
        try {
            result = backup.invoke(null, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getTargetException();
            throw (cause != null) ? cause : e;
        }

        if (frame.type().returnType() != void.class) {
            accessor.setValue(EmulatedStackFrame.RETURN_VALUE_IDX, result);
        }
    }
}
