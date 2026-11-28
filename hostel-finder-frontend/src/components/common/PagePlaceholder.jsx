function PagePlaceholder({ title, description, route }) {
    return (
        <section>
            <div className="page-header">
                <h1>{title}</h1>
                {description && <p>{description}</p>}
            </div>
            <div className="placeholder-box">
                <p>
                    Placeholder page for <code>{route}</code>. This will be built in a later task.
                </p>
            </div>
        </section>
    );
}

export default PagePlaceholder;