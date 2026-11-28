import { useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';
import useHostels from '../hooks/useHostels.js';
import { DEFAULT_SORT, SORT_OPTIONS } from '../api/hostelApi.js';
import HostelCard from '../components/hostel/HostelCard.jsx';
import HostelFilters from '../components/hostel/HostelFilters.jsx';
import Pagination from '../components/common/Pagination.jsx';
import StatusMessage from '../components/common/StatusMessage.jsx';

const FILTER_KEYS = ['city', 'minRent', 'maxRent', 'genderPreference'];

function readFilters(searchParams) {
    const sort = searchParams.get('sort');

    return {
        city: searchParams.get('city') ?? '',
        minRent: searchParams.get('minRent') ?? '',
        maxRent: searchParams.get('maxRent') ?? '',
        genderPreference: searchParams.get('genderPreference') ?? '',
        sort: SORT_OPTIONS.some((option) => option.value === sort) ? sort : DEFAULT_SORT,
        page: Math.max(1, Number(searchParams.get('page')) || 1),
    };
}

function HostelListPage() {
    const [searchParams, setSearchParams] = useSearchParams();
    const filters = useMemo(() => readFilters(searchParams), [searchParams]);
    const { status, error, hostels, totalPages, totalElements, reload } = useHostels(filters);

    const hasActiveFilters = FILTER_KEYS.some((key) => filters[key] !== '');
    const filtersKey = JSON.stringify(FILTER_KEYS.map((key) => filters[key]));

    const updateParams = (changes) => {
        const next = new URLSearchParams(searchParams);

        Object.entries(changes).forEach(([key, value]) => {
            const isDefault =
                (key === 'sort' && value === DEFAULT_SORT) || (key === 'page' && value === 1);
            if (value === '' || value == null || isDefault) {
                next.delete(key);
            } else {
                next.set(key, String(value));
            }
        });

        setSearchParams(next);
    };

    const applyFilters = (values) => updateParams({ ...values, page: 1 });

    const resetFilters = () =>
        updateParams({ city: '', minRent: '', maxRent: '', genderPreference: '', page: 1 });

    const changeSort = (event) => updateParams({ sort: event.target.value, page: 1 });

    const changePage = (page) => {
        updateParams({ page });
        window.scrollTo({ top: 0 });
    };

    const renderResults = () => {
        if (status === 'loading') {
            return <StatusMessage title="Loading hostels…" />;
        }

        if (status === 'error') {
            return (
                <StatusMessage
                    variant="error"
                    title="Could not load hostels"
                    action={
                        <button type="button" className="btn btn-primary" onClick={reload}>
                            Try again
                        </button>
                    }
                >
                    {error}
                </StatusMessage>
            );
        }

        if (hostels.length === 0) {
            return (
                <StatusMessage
                    title="No hostels found"
                    action={
                        hasActiveFilters ? (
                            <button type="button" className="btn btn-outline" onClick={resetFilters}>
                                Clear filters
                            </button>
                        ) : null
                    }
                >
                    {hasActiveFilters
                        ? 'Try a different city or widen your rent range.'
                        : 'There are no hostels listed yet. Please check back soon.'}
                </StatusMessage>
            );
        }

        return (
            <>
                <div className="results-toolbar">
                    <p className="results-toolbar__count" aria-live="polite">
                        {totalElements} {totalElements === 1 ? 'hostel' : 'hostels'} found
                        {filters.city && <> in &ldquo;{filters.city}&rdquo;</>}
                    </p>

                    <div className="results-toolbar__sort">
                        <label htmlFor="sort-select">Sort by</label>
                        <select
                            id="sort-select"
                            className="form-input"
                            value={filters.sort}
                            onChange={changeSort}
                        >
                            {SORT_OPTIONS.map((option) => (
                                <option key={option.value} value={option.value}>
                                    {option.label}
                                </option>
                            ))}
                        </select>
                    </div>
                </div>

                <div className="hostel-grid">
                    {hostels.map((hostel) => (
                        <HostelCard key={hostel.id} hostel={hostel} />
                    ))}
                </div>

                <Pagination page={filters.page} totalPages={totalPages} onPageChange={changePage} />
            </>
        );
    };

    return (
        <section>
            <div className="page-header">
                <h1>Find Hostels</h1>
                <p>Browse hostels and narrow them down by city, rent and gender preference.</p>
            </div>

            <div className="listing">
                <aside className="listing__filters" aria-label="Hostel filters">
                    <HostelFilters
                        key={filtersKey}
                        values={filters}
                        onApply={applyFilters}
                        onReset={resetFilters}
                    />
                </aside>

                <div className="listing__results">{renderResults()}</div>
            </div>
        </section>
    );
}

export default HostelListPage;