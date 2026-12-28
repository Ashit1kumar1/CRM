// Mirrors the backend rules in com.example.otpaccount.validation.ValidationPatterns.

const NAME = /^\p{L}[\p{L} .'-]*$/u
const EMAIL = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$/
const MOBILE =
  /^\+(?:1|7|2[07]|3[0-4679]|4[013-9]|5[1-8]|6[0-6]|8[1246]|9[0-58]|2[1-689]\d|3[578]\d|42\d|5[09]\d|6[7-9]\d|8[0357-9]\d|9[679]\d)\d{10}$/
const OTP = /^\d{6}$/
// Application number, e.g. MHPUUGBBA2027000001 (older accounts have 12 digits).
const APPLICATION_NUMBER = /^[A-Z0-9]{8,32}$/
export const APPLICATION_NUMBER_MAX = 32

/** Upper-cases and drops anything but letters and digits, as the user types. */
export const normalizeApplicationNumber = (value: string) =>
  value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, APPLICATION_NUMBER_MAX)

export const normalizeSpaces = (value: string) => value.trim().replace(/\s+/g, ' ')

export interface RegistrationForm {
  name: string
  email: string
  courseLevel: string
  course: string
  countryCode: string
  mobile: string
  /** Ids from the dropdowns; '' until selected. */
  stateId: string
  cityId: string
}

export type RegistrationErrors = Partial<
  Record<'name' | 'email' | 'courseLevel' | 'course' | 'mobileNumber' | 'stateId' | 'cityId', string>
>

export function toMobileNumber(countryCode: string, mobile: string): string {
  return countryCode + mobile.replace(/\D/g, '')
}

export function validateRegistration(form: RegistrationForm): RegistrationErrors {
  const errors: RegistrationErrors = {}

  const name = normalizeSpaces(form.name)
  if (!name) errors.name = 'Name is required.'
  else if (name.length < 2 || name.length > 100) errors.name = 'Name must be 2 to 100 characters.'
  else if (!NAME.test(name)) errors.name = "Name may contain only letters, spaces, dots, apostrophes and hyphens."

  const email = form.email.trim()
  if (!email) errors.email = 'Email is required.'
  else if (email.length > 254 || !EMAIL.test(email)) errors.email = 'Enter a valid email address.'

  if (!form.stateId) errors.stateId = 'Select a state.'
  if (!form.cityId) errors.cityId = 'Select a city.'

  if (!form.courseLevel) errors.courseLevel = 'Select a course level.'
  if (!form.course) errors.course = form.courseLevel ? 'Select a course.' : 'Select a course level first.'

  const digits = form.mobile.replace(/\D/g, '')
  if (!digits) errors.mobileNumber = 'Mobile number is required.'
  else if (digits.length !== 10) errors.mobileNumber = 'Mobile number must be exactly 10 digits.'
  else if (!MOBILE.test(toMobileNumber(form.countryCode, digits)))
    errors.mobileNumber = 'Enter a valid mobile number with a country code.'

  return errors
}

export const isValidOtp = (otp: string) => OTP.test(otp)
export const isValidApplicationNumber = (value: string) => APPLICATION_NUMBER.test(value)

export const COUNTRY_CODES = [
  { code: '+91', label: 'India (+91)' },
  { code: '+1', label: 'USA / Canada (+1)' },
  { code: '+44', label: 'United Kingdom (+44)' },
  { code: '+61', label: 'Australia (+61)' },
  { code: '+971', label: 'UAE (+971)' },
  { code: '+65', label: 'Singapore (+65)' },
  { code: '+49', label: 'Germany (+49)' },
  { code: '+33', label: 'France (+33)' },
  { code: '+81', label: 'Japan (+81)' },
  { code: '+86', label: 'China (+86)' },
]
