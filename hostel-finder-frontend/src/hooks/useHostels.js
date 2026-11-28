import { useCallback, useEffect, useState } from 'react';
import { getApiErrorMessage, getHostels } from '../api/hostelApi.js';

// `filters` must be a stable object (memoize it in the caller).
function useHostels(filters) {
    const [reloadKey, setReloadKey] = useState(0);
    const [result, setResult] = useState({ key: null, data: null, error: '' });

    const requestKey = `${JSON.stringify(filters)}#${reloadKey}`;

    useEffect(() => {
        const controller = new AbortController();

        getHostels(filters, controller.signal)
            .then((data) => setResult({ key: requestKey, data, error: '' }))
            .catch((error) => {
                if (controller.signal.aborted) return; // superseded by a newer request
                setResult({ key: requestKey, data: null, error: getApiErrorMessage(error) });
            });

        return () => controller.abort();
    }, [filters, requestKey]);

    const reload = useCallback(() => setReloadKey((key) => key + 1), []);

    // A result only counts if it belongs to the current request.
    const isCurrent = result.key === requestKey;
    const status = !isCurrent ? 'loading' : result.error ? 'error' : 'success';

    return {
        status,
        error: result.error,
        hostels: isCurrent && result.data ? result.data.items : [],
        totalPages: isCurrent && result.data ? result.data.totalPages : 1,
        totalElements: isCurrent && result.data ? result.data.totalElements : 0,
        reload,
    };
}

export default useHostels;