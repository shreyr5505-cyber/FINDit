import { useCallback, useState } from 'react';
import { getErrorMessage, getErrorStatus, getFieldErrors } from '../api/errors.js';

const IDLE = { busy: false, error: '', errorStatus: null, fieldErrors: {} };

// Runs one user action (a button press or form submit) and tracks whether it is running and
// how it failed. `run(fn)` resolves to { ok: true, result } or { ok: false }; it never throws.
function useAsyncAction() {
    const [state, setState] = useState(IDLE);

    const run = useCallback(async (action) => {
        setState({ ...IDLE, busy: true });
        try {
            const result = await action();
            setState(IDLE);
            return { ok: true, result };
        } catch (error) {
            setState({
                busy: false,
                error: getErrorMessage(error),
                errorStatus: getErrorStatus(error),
                fieldErrors: getFieldErrors(error),
            });
            return { ok: false };
        }
    }, []);

    const reset = useCallback(() => setState(IDLE), []);

    return { ...state, run, reset };
}

export default useAsyncAction;
