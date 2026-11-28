import { Link } from 'react-router-dom';

function Footer() {
    return (
        <footer className="footer">
            <div className="container footer__inner">
                <div>
                    <span className="footer__brand">FINDit</span>
                    <p>Student accommodation, simplified.</p>
                </div>

                <ul className="footer__links">
                    <li><Link to="/">Home</Link></li>
                    <li><Link to="/hostels">Find Hostels</Link></li>
                </ul>

                <p>&copy; {new Date().getFullYear()} FINDit</p>
            </div>
        </footer>
    );
}

export default Footer;