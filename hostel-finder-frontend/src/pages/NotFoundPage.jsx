import { Link } from 'react-router-dom';

function NotFoundPage() {
    return (
        <section>
            <div className="page-header">
                <h1>Page not found</h1>
                <p>The page you are looking for doesn't exist.</p>
            </div>
            <Link to="/" className="btn btn-primary">
                Back to Home
            </Link>
        </section>
    );
}

export default NotFoundPage;