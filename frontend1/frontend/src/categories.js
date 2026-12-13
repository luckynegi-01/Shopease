import { api } from './api'

const make = (name, icon, words) => ({ name, icon, keywords: new RegExp(`\\b(${words})(s|es)?\\b`, 'i') })

export const categories = [
  make('Electronics', '🎧', 'electronic|headphone|earphone|earbud|smart watch|watch|keyboard|mouse|laptop|camera|phone|mobile|speaker|charger|gadget|tv'),
  make('Fashion', '🧥', 'fashion|shirt|t-shirt|jeans|kurta|saree|clothing|hoodie|jacket|dress|shoe|sneaker|sandal|bag|backpack|apparel'),
  make('Home & Living', '🛋️', 'home|desk|lamp|kitchen|furniture|sofa|decor|mug|cookware|bedsheet|curtain'),
  make('Beauty & Personal Care', '🧴', 'beauty|skin|cosmetic|makeup|shampoo|perfume|lipstick|cream'),
  make('Sports & Outdoors', '🏏', 'sport|outdoor|fitness|exercise|camping|yoga|cricket|football|bat'),
  make('Toys & Games', '🧸', 'toy|game|puzzle|plush|teddy|doll'),
  make('Automotive', '🚗', 'automotive|car|bike|tyre|tire|wheel|helmet'),
  make('Books & Stationery', '📚', 'book|stationery|notebook|pen|paper|journal'),
  make('Health & Wellness', '💚', 'health|wellness|vitamin|medical|protein'),
]

// Admin panel wali list server se aati hai; fail ho to upar wali default list chalti hai
const defaults = [...categories]
export async function loadCategories() {
  const rows = await api('/api/categories')
  if (!rows.length) return
  categories.splice(0, categories.length, ...rows.map(r => {
    const old = defaults.find(d => d.name === r.name)
    const words = r.name.toLowerCase().replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
    return { name: r.name, icon: r.icon || old?.icon || '🏷️', keywords: old?.keywords || new RegExp(`\\b${words}\\b`, 'i') }
  }))
}

export function categoryOf(p) {
  if (p.category) return p.category
  const find = text => categories.find(c => c.keywords.test(text || ''))?.name
  return find(p.title) || find(p.description) || 'Other'
}