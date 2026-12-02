import React, { useState } from 'react';
import { Building2, ChevronDown, ChevronRight, Globe, MapPin, Pencil, Phone } from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { CollegeProfileResponse } from '@/types';

interface CollegeProfileCardProps {
  profile: CollegeProfileResponse;
  collegeCode: string;
  isEditable: boolean;
  onEdit: () => void;
}

export const CollegeProfileCard: React.FC<CollegeProfileCardProps> = ({
  profile,
  collegeCode,
  isEditable,
  onEdit,
}) => {
  const [showFullDetails, setShowFullDetails] = useState(false);

  const locationSummary = [profile.city, profile.state, profile.country]
    .filter(Boolean)
    .join(', ');

  const fullAddress = [
    profile.addressLine1,
    profile.addressLine2,
    `${profile.city}, ${profile.state} ${profile.postalCode}`.trim(),
    profile.country,
  ]
    .filter(Boolean)
    .join(', ');

  return (
    <div className="rounded-2xl border border-line bg-surface shadow-sm p-5 sm:p-6 space-y-4">
      {/* Header */}
      <div className="flex items-start sm:items-center justify-between gap-3 pb-3.5 border-b border-line">
        <div className="flex items-center gap-2.5 min-w-0">
          <div className="h-8 w-8 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
            <Building2 className="h-4 w-4" />
          </div>
          <h3 className="text-base font-semibold text-content-primary leading-snug">
            Institutional Information (Summary)
          </h3>
        </div>
        {isEditable && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={onEdit}
            className="text-xs shrink-0"
          >
            <Pencil className="h-3.5 w-3.5 mr-1.5" />
            Edit
          </Button>
        )}
      </div>

      {/* Key-Value Summary Rows */}
      <dl className="divide-y divide-line text-xs sm:text-sm">
        <div className="py-2.5 grid grid-cols-12 gap-3 items-baseline">
          <dt className="col-span-5 text-content-secondary font-medium">
            College Name
          </dt>
          <dd className="col-span-7 text-content-primary font-medium break-words">
            {profile.legalName || 'Not specified'}
          </dd>
        </div>

        <div className="py-2.5 grid grid-cols-12 gap-3 items-center">
          <dt className="col-span-5 text-content-secondary font-medium">
            College Code
          </dt>
          <dd className="col-span-7">
            <span className="inline-flex items-center font-mono font-semibold text-content-primary bg-subtle px-2 py-0.5 rounded text-xs border border-line">
              {collegeCode}
            </span>
          </dd>
        </div>

        <div className="py-2.5 grid grid-cols-12 gap-3 items-baseline">
          <dt className="col-span-5 text-content-secondary font-medium">
            Affiliated University
          </dt>
          <dd className="col-span-7 text-content-primary font-medium break-words">
            {profile.affiliatedUniversityName || 'Autonomous / Independent'}
          </dd>
        </div>

        <div className="py-2.5 grid grid-cols-12 gap-3 items-baseline">
          <dt className="col-span-5 text-content-secondary font-medium">
            Location
          </dt>
          <dd className="col-span-7 text-content-primary break-words">
            {locationSummary || 'Not specified'}
          </dd>
        </div>

        <div className="py-2.5 grid grid-cols-12 gap-3 items-baseline">
          <dt className="col-span-5 text-content-secondary font-medium">
            Contact Phone
          </dt>
          <dd className="col-span-7 text-content-primary flex items-center gap-1.5">
            <Phone className="h-3.5 w-3.5 text-content-secondary shrink-0" />
            <span>{profile.contactPhone || 'Not specified'}</span>
          </dd>
        </div>
      </dl>

      {/* Expanded Full Details */}
      {showFullDetails && (
        <div className="rounded-xl bg-subtle/70 border border-line p-3.5 space-y-2.5 text-xs">
          <div className="flex items-start gap-2">
            <MapPin className="h-3.5 w-3.5 text-content-secondary mt-0.5 shrink-0" />
            <div>
              <p className="font-semibold text-content-primary">Registered Address</p>
              <p className="text-content-secondary mt-0.5 leading-relaxed">
                {fullAddress || 'No address provided'}
              </p>
            </div>
          </div>
          <div className="flex items-start gap-2">
            <Globe className="h-3.5 w-3.5 text-content-secondary mt-0.5 shrink-0" />
            <div className="min-w-0">
              <p className="font-semibold text-content-primary">Official Website</p>
              {profile.websiteUrl ? (
                <a
                  href={profile.websiteUrl}
                  target="_blank"
                  rel="noreferrer noopener"
                  className="text-primary hover:underline break-all mt-0.5 inline-block"
                >
                  {profile.websiteUrl}
                </a>
              ) : (
                <p className="text-content-secondary mt-0.5">Not specified</p>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Footer Toggle */}
      <div className="pt-1 flex justify-end">
        <button
          type="button"
          onClick={() => setShowFullDetails((prev) => !prev)}
          className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:text-primary-hover transition-colors"
        >
          <span>{showFullDetails ? 'Hide Full Details' : 'View Full Details'}</span>
          {showFullDetails ? (
            <ChevronDown className="h-3.5 w-3.5" />
          ) : (
            <ChevronRight className="h-3.5 w-3.5" />
          )}
        </button>
      </div>
    </div>
  );
};
