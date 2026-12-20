export interface LeadPhoneLinks {
  telHref: string;
  whatsappHref: string;
  displayDigits: string;
}

/**
 * Extracts a callable phone number from a CRM lead's contact string
 * and builds direct `tel:` and `https://wa.me/` links (auto-prefixing BR +55 for 10/11-digit DDD numbers).
 */
export function getLeadContactLinks(contact?: string | null): LeadPhoneLinks | null {
  if (!contact) return null;
  const digits = contact.replace(/\D/g, '');
  if (digits.length < 8 || digits.length > 15) return null;

  // Brazilian DDD + 8 or 9 digits (10 or 11 digits) -> prepend country code 55
  const fullInternational =
    digits.length === 10 || digits.length === 11 ? `55${digits}` : digits;

  const telHref =
    fullInternational.length >= 12 ? `tel:+${fullInternational}` : `tel:${digits}`;

  return {
    telHref,
    whatsappHref: `https://wa.me/${fullInternational}`,
    displayDigits: digits,
  };
}
