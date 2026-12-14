import { Link, useLocation } from 'react-router-dom'

const OWNER = { name: 'Lucky Singh Negi', email: 'shopease102@gmail.com', phone: '+91 7389633048', address: '148, Bhopal, Madhya Pradesh, India' }

const PAGES = {
  '/terms': ['Terms and Conditions', [
    ['About ShopEase', `ShopEase is an online marketplace operated by ${OWNER.name}. Independent sellers list and ship their own products.`],
    ['Accounts', 'You must give correct information and keep your password safe. We may suspend accounts used for fraud or misuse.'],
    ['Pricing and payment', 'Prices are shown in Indian Rupees on each product. Online payments are processed by Razorpay. We do not store your card or UPI PIN details.'],
    ['Sellers', 'Sellers are responsible for accurate listings, lawful products, stock and delivery. ShopEase charges a 10% platform fee on each sale.'],
    ['Prohibited items', 'Illegal, counterfeit, stolen or unsafe products may not be sold.'],
    ['Law', 'These terms are governed by the laws of India.']]],
  '/privacy': ['Privacy Policy', [
    ['What we collect', 'Name, email, shipping address, order history and payment reference numbers.'],
    ['Why we use it', 'To run your account, process and deliver orders, send password emails and prevent fraud.'],
    ['Who receives it', 'Sellers receive the details needed to deliver your order. Our service providers include Razorpay (payments), Brevo (email), and Vercel, Render and TiDB (hosting and database).'],
    ['Browser storage', 'We store your login session in your browser and your wishlist in your account.'],
    ['Your choices', `To see, correct or delete your data, write to ${OWNER.email}.`]]],
  '/refund-policy': ['Cancellation and Refund Policy', [
    ['Cancellation', 'You can request cancellation by email before the order is shipped.'],
    ['Returns', 'Report damaged, defective or wrong items within 7 days of delivery, with your order number and photos.'],
    ['Refunds', 'Approved refunds are initiated within 5 to 7 working days to the original payment method. Your bank may take extra time to credit it.']]],
  '/shipping-policy': ['Shipping Policy', [
    ['Delivery', 'Sellers ship to the address given at checkout. Orders are usually dispatched within 2 working days and delivered within 5 to 10 working days.'],
    ['Delays', `Weather, holidays or courier issues can cause delays. For help, write to ${OWNER.email}.`]]],
  '/contact': ['Contact Us', [
    ['Business owner', OWNER.name], ['Email', OWNER.email], ['Phone', OWNER.phone], ['Address', OWNER.address]]]
}

export default function Policy() {
  const { pathname } = useLocation()
  const [title, sections] = PAGES[pathname] || PAGES['/terms']
  return <div className="wrap" style={{ maxWidth: 760, padding: '32px 16px' }}>
    <h1>{title}</h1>
    {sections.map(([h, text]) => <section key={h}><h3>{h}</h3><p>{text}</p></section>)}
    <p>{Object.entries(PAGES).map(([path, [name]]) => <Link key={path} to={path} style={{ marginRight: 14 }}>{name}</Link>)}</p>
  </div>
}