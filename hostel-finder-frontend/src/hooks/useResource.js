import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import { getErrorMessage, getErrorStatus } from '../api/errors.js';

// Loads data with `load(signal)` and keeps loading/error state for the page.
//
// - `resourceKey` says what is being loaded (for example `hostel-4`). When it changes, the old
//   data is dropped. `load` must be stable (wrap it in useCallback) and depend on the same inputs.
// - `reload()` fetches again and keeps showing the current data meanwhile ('refreshing').
//
// status: 'loading' | 'refreshing' | 'success' | 'error'
function useResource(resourceKey, load) {
    const [reloadKey, setReloadKey] = useState(0);
    const [result, setResult] = useState({
        key: null,
        resourceKey: null,
        data: null,
        error: '',
        errorStatus: null,
    });

    const requestKey = `${resourceKey}#${reloadKey}`;

    useEffect(() => {
        const controller = new AbortController();

        load(controller.signal)
            .then((data) =>
                setResult({ key: requestKey, resourceKey, data, error: '', errorStatus: null }),
            )
            .catch((error) => {
                if (controller.signal.aborted || axios.isCancel(error)) return; // superseded
                setResult({
                    key: requestKey,
                    resourceKey,
                    data: null,
                    error: getErrorMessage(error),
                    errorStatus: getErrorStatus(error),
                });
            });

        return () => controller.abort();
    }, [load, requestKey, resourceKey]);

    const reload = useCallback(() => setReloadKey((key) => key + 1), []);

    const isCurrent = result.key === requestKey;
    const sameResource = result.resourceKey === resourceKey;

    let status;
    if (isCurrent) {
        status = result.error ? 'error' : 'success';
    } else {
        status = sameResource && result.data !== null ? 'refreshing' : 'loading';
    }

    return {
        status,
        data: isCurrent || sameResource ? result.data : null,
        error: isCurrent ? result.error : '',
        errorStatus: isCurrent ? result.errorStatus : null,
        reload,
    };
}

export default useResource;
